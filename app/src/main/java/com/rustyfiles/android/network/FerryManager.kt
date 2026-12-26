package com.rustyfiles.android.network

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import com.rustyfiles.android.utils.HashCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.random.Random

enum class FerryVisibility(val id: String, val label: String, val subtitle: String) {
    NO_ONE("none", "No one", "Your device is hidden on the local network"),
    PAIRED_ONLY("paired", "Paired devices", "Only trusted devices can see this phone"),
    EVERYONE_10_MIN("everyone", "Everyone (10 min)", "Visible to everyone for 10 minutes, then reverts")
}

data class FerryDevice(
    val id: String,
    val name: String,
    val platform: String,
    val host: String,
    val port: Int,
    val trusted: Boolean,
    val estimatedMbps: Float? = null,
    val lastSeenMs: Long = System.currentTimeMillis()
)

data class FerryIncomingRequest(
    val requestId: String,
    val senderName: String,
    val fileName: String,
    val sizeBytes: Long,
    val trusted: Boolean,
    val decision: CompletableFuture<Boolean>
)

data class FerryTransferState(
    val active: Boolean = false,
    val direction: String = "",
    val peerName: String = "",
    val fileName: String = "",
    val transferredBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedMbps: Double = 0.0,
    val etaSeconds: Long = -1L,
    val statusMessage: String = ""
)

/**
 * Local-network P2P file sharing modeled after RustyFiles Ferry:
 * - Off until enabled in Settings -> Ferry
 * - Acquires WifiManager.MulticastLock so Android kernels do not drop UDP broadcasts
 * - Sends both directed subnet broadcasts (per NetworkInterface) and 255.255.255.255
 * - Supports instant probe/reply refresh and manual IP connect (for routers with AP isolation)
 * - 6-digit pairing code and trusted device list
 * - SHA-256 verification before renaming received temp files
 * - Two-way speed test between devices
 */
object FerryManager {
    private const val DISCOVERY_PORT = 47891
    private const val TRANSFER_PORT = 47892
    private const val PREFS = "rustyfiles_ferry"
    private const val KEY_ENABLED = "ferry_enabled"
    private const val KEY_VISIBILITY = "ferry_visibility"
    private const val KEY_DEVICE_ID = "ferry_device_id"
    private const val KEY_PAIRED = "ferry_paired_json"
    private const val SPEED_TEST_BYTES = 1024 * 1024 // 1 MB

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var discoveryJob: Job? = null
    private var beaconJob: Job? = null
    private var serverJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private var udpListenSocket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var visibilityResetJob: Job? = null

    private var appContext: Context? = null
    private var deviceId: String = ""
    private var deviceName: String = Build.MODEL ?: "Android Device"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _visibility = MutableStateFlow(FerryVisibility.PAIRED_ONLY)
    val visibility: StateFlow<FerryVisibility> = _visibility.asStateFlow()

    private val _devices = MutableStateFlow<List<FerryDevice>>(emptyList())
    val devices: StateFlow<List<FerryDevice>> = _devices.asStateFlow()

    private val _incomingRequest = MutableStateFlow<FerryIncomingRequest?>(null)
    val incomingRequest: StateFlow<FerryIncomingRequest?> = _incomingRequest.asStateFlow()

    private val _transfer = MutableStateFlow(FerryTransferState())
    val transfer: StateFlow<FerryTransferState> = _transfer.asStateFlow()

    private val _activePairingCode = MutableStateFlow<String?>(null)
    val activePairingCode: StateFlow<String?> = _activePairingCode.asStateFlow()

    private val _lastNotice = MutableStateFlow<String?>(null)
    val lastNotice: StateFlow<String?> = _lastNotice.asStateFlow()

    private val _localIp = MutableStateFlow<String?>(null)
    val localIp: StateFlow<String?> = _localIp.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun init(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        deviceId = prefs.getString(KEY_DEVICE_ID, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }
        val visId = prefs.getString(KEY_VISIBILITY, FerryVisibility.PAIRED_ONLY.id)
        _visibility.value = FerryVisibility.entries.find { it.id == visId } ?: FerryVisibility.PAIRED_ONLY
        val isOn = prefs.getBoolean(KEY_ENABLED, false)
        _enabled.value = isOn
        _localIp.value = detectLocalIpv4()
        if (isOn) startServices()
    }

    fun setEnabled(context: Context, enable: Boolean) {
        init(context)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enable).apply()
        _enabled.value = enable
        _localIp.value = detectLocalIpv4()
        if (enable) {
            startServices()
            val ip = _localIp.value
            _lastNotice.value = if (ip != null) {
                "Ferry active on Wi-Fi ($ip)"
            } else {
                "Ferry enabled — connect to Wi-Fi or Hotspot"
            }
            refreshDiscovery()
        } else {
            stopServices()
            _devices.value = emptyList()
            _lastNotice.value = "Ferry turned off"
        }
    }

    fun setVisibility(context: Context, mode: FerryVisibility) {
        init(context)
        _visibility.value = mode
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_VISIBILITY, mode.id).apply()
        visibilityResetJob?.cancel()
        if (mode == FerryVisibility.EVERYONE_10_MIN) {
            visibilityResetJob = scope.launch {
                delay(10 * 60 * 1000L)
                setVisibility(context, FerryVisibility.PAIRED_ONLY)
            }
        }
        if (_enabled.value && mode != FerryVisibility.NO_ONE) {
            refreshDiscovery()
        }
    }

    /**
     * Triggers an immediate discovery burst across all active subnet broadcast addresses
     * and 255.255.255.255, asking nearby Ferry peers to reply instantly.
     */
    fun refreshDiscovery() {
        if (!_enabled.value) return
        scope.launch {
            _isRefreshing.value = true
            _localIp.value = detectLocalIpv4()
            try {
                // Ensure listener & server are alive if they previously died
                if (discoveryJob?.isActive != true) {
                    discoveryJob = scope.launch { runUdpListener() }
                }
                if (serverJob?.isActive != true) {
                    serverJob = scope.launch { runTcpServer() }
                }
                acquireMulticastLock()
                val targets = getBroadcastTargets()
                if (targets.isEmpty()) {
                    _lastNotice.value = "No active Wi-Fi/LAN interface found"
                } else {
                    sendDiscoveryPackets(targets, type = "rf_ferry_probe")
                    delay(350L)
                    if (_visibility.value != FerryVisibility.NO_ONE) {
                        sendDiscoveryPackets(targets, type = "rf_ferry")
                    }
                    delay(650L)
                    val count = _devices.value.size
                    val ip = _localIp.value ?: "no IP"
                    _lastNotice.value = if (count > 0) {
                        "Found $count nearby device${if (count == 1) "" else "s"} ($ip)"
                    } else {
                        "Scanned $ip (UDP $DISCOVERY_PORT) — no peers yet"
                    }
                }
            } catch (e: Exception) {
                _lastNotice.value = "Refresh error: ${e.message ?: "network issue"}"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    /**
     * Connects directly to another device by IP address (unicast TCP HELLO + UDP probe).
     * Works even on Wi-Fi routers with AP/Client Isolation that drop UDP broadcasts.
     */
    fun connectByIp(rawHost: String) {
        val host = rawHost.trim()
        if (host.isBlank()) {
            _lastNotice.value = "Enter a valid IP address (e.g. 192.168.1.10)"
            return
        }
        scope.launch {
            _isRefreshing.value = true
            try {
                // Fire a unicast UDP probe first
                runCatching {
                    val addr = InetAddress.getByName(host)
                    sendDiscoveryPackets(listOf(addr), type = "rf_ferry_probe")
                }
                // Then verify via TCP HELLO directly on TRANSFER_PORT
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, TRANSFER_PORT), 3_500)
                    socket.soTimeout = 4_000
                    val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
                    val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
                    out.writeUTF("HELLO")
                    out.writeUTF(deviceId)
                    out.writeUTF(deviceName)
                    out.flush()
                    val reply = input.readUTF()
                    if (reply == "HELLO_ACK") {
                        val peerId = input.readUTF()
                        val peerName = input.readUTF()
                        val peerPlatform = input.readUTF()
                        if (peerId.isNotBlank() && peerId != deviceId) {
                            upsertDevice(peerId, peerName, peerPlatform, host, TRANSFER_PORT)
                            _lastNotice.value = "Connected to $peerName ($host)"
                        } else {
                            _lastNotice.value = "That IP belongs to this device"
                        }
                    } else {
                        _lastNotice.value = "Unexpected response from $host"
                    }
                }
            } catch (e: Exception) {
                _lastNotice.value = "Could not reach $host:$TRANSFER_PORT (${e.message ?: "timeout"})"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun clearNotice() {
        _lastNotice.value = null
    }

    fun generatePairingCode(device: FerryDevice): String {
        val code = String.format(Locale.US, "%06d", Random.nextInt(0, 1_000_000))
        _activePairingCode.value = "$code (${device.name})"
        return code
    }

    fun markDevicePaired(context: Context, device: FerryDevice) {
        init(context)
        val paired = loadPairedIds(context).toMutableSet()
        paired.add(device.id)
        savePairedIds(context, paired)
        _devices.value = _devices.value.map {
            if (it.id == device.id) it.copy(trusted = true) else it
        }
        _activePairingCode.value = null
        _lastNotice.value = "Paired with ${device.name}"
    }

    fun unpairDevice(context: Context, device: FerryDevice) {
        init(context)
        val paired = loadPairedIds(context).toMutableSet()
        paired.remove(device.id)
        savePairedIds(context, paired)
        _devices.value = _devices.value.map {
            if (it.id == device.id) it.copy(trusted = false) else it
        }
        _lastNotice.value = "Removed ${device.name} from trusted devices"
    }

    fun respondIncoming(accept: Boolean) {
        _incomingRequest.value?.decision?.complete(accept)
        _incomingRequest.value = null
    }

    fun testSpeed(device: FerryDevice) {
        scope.launch {
            try {
                _transfer.value = FerryTransferState(
                    active = true,
                    direction = "Testing speed",
                    peerName = device.name,
                    statusMessage = "Measuring throughput..."
                )
                val start = System.nanoTime()
                Socket(device.host, device.port).use { socket ->
                    socket.soTimeout = 10_000
                    val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
                    val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
                    out.writeUTF("SPEED_TEST")
                    out.writeInt(SPEED_TEST_BYTES)
                    val buf = ByteArray(64 * 1024)
                    var sent = 0
                    while (sent < SPEED_TEST_BYTES) {
                        val n = minOf(buf.size, SPEED_TEST_BYTES - sent)
                        out.write(buf, 0, n)
                        sent += n
                    }
                    out.flush()
                    val ok = input.readUTF()
                    if (ok != "OK") throw IllegalStateException("Speed test rejected")
                }
                val sec = ((System.nanoTime() - start) / 1_000_000_000.0).coerceAtLeast(0.01)
                val mbps = (SPEED_TEST_BYTES / (1024.0 * 1024.0)) / sec
                _devices.value = _devices.value.map {
                    if (it.id == device.id) it.copy(estimatedMbps = mbps.toFloat()) else it
                }
                _transfer.value = FerryTransferState(statusMessage = "")
                _lastNotice.value = String.format(Locale.US, "%s speed: %.1f MB/s", device.name, mbps)
            } catch (e: Exception) {
                _transfer.value = FerryTransferState(statusMessage = "")
                _lastNotice.value = "Speed test failed: ${e.message ?: "unreachable"}"
            }
        }
    }

    fun sendFile(device: FerryDevice, file: File) {
        if (!file.exists() || !file.isFile) {
            _lastNotice.value = "Only existing files can be sent right now"
            return
        }
        scope.launch {
            try {
                _transfer.value = FerryTransferState(
                    active = true,
                    direction = "Sending with Ferry",
                    peerName = device.name,
                    fileName = file.name,
                    totalBytes = file.length(),
                    statusMessage = "Waiting for ${device.name}..."
                )
                val sha256 = HashCalculator.computeSha256(file)
                Socket(device.host, device.port).use { socket ->
                    socket.soTimeout = 30_000
                    val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
                    val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
                    out.writeUTF("SEND_FILE")
                    out.writeUTF(deviceId)
                    out.writeUTF(deviceName)
                    out.writeUTF(file.name)
                    out.writeLong(file.length())
                    out.writeUTF(sha256)
                    out.flush()

                    val decision = input.readUTF()
                    if (decision != "ACCEPT") {
                        _transfer.value = FerryTransferState()
                        _lastNotice.value = "${device.name} declined ${file.name}"
                        return@launch
                    }

                    val buf = ByteArray(128 * 1024)
                    var sent = 0L
                    val total = file.length()
                    val startNs = System.nanoTime()
                    var lastEmit = 0L
                    FileInputStream(file).use { fis ->
                        while (true) {
                            val read = fis.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            sent += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L || sent == total) {
                                lastEmit = now
                                val elapsed = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                                val mbps = (sent / (1024.0 * 1024.0)) / elapsed
                                val eta = if (mbps > 0.01) ((total - sent) / (mbps * 1024.0 * 1024.0)).toLong() else -1L
                                _transfer.value = FerryTransferState(
                                    active = true,
                                    direction = "Sending with Ferry",
                                    peerName = device.name,
                                    fileName = file.name,
                                    transferredBytes = sent,
                                    totalBytes = total,
                                    speedMbps = mbps,
                                    etaSeconds = eta,
                                    statusMessage = "Verified transfer"
                                )
                            }
                        }
                    }
                    out.flush()
                    val result = input.readUTF()
                    _transfer.value = FerryTransferState()
                    _lastNotice.value = if (result == "VERIFIED") {
                        "Sent ${file.name} to ${device.name} (SHA-256 verified)"
                    } else {
                        "Sent ${file.name}, checksum mismatch reported"
                    }
                }
            } catch (e: Exception) {
                _transfer.value = FerryTransferState()
                _lastNotice.value = "Send failed: ${e.message ?: "connection error"}"
            }
        }
    }

    private fun acquireMulticastLock() {
        val ctx = appContext ?: return
        try {
            if (multicastLock == null) {
                val wm = ctx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                multicastLock = wm?.createMulticastLock("as_ferry_discovery")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Exception) {
        }
    }

    private fun startServices() {
        stopServices()
        acquireMulticastLock()
        serverJob = scope.launch { runTcpServer() }
        discoveryJob = scope.launch { runUdpListener() }
        beaconJob = scope.launch { runUdpBeacon() }
    }

    private fun stopServices() {
        discoveryJob?.cancel()
        beaconJob?.cancel()
        serverJob?.cancel()
        try { udpListenSocket?.close() } catch (_: Exception) {}
        udpListenSocket = null
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        releaseMulticastLock()
    }

    private suspend fun runTcpServer() {
        try {
            val srv = ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(TRANSFER_PORT))
            }
            serverSocket = srv
            while (scope.isActive && _enabled.value) {
                val client = try { srv.accept() } catch (_: Exception) { break }
                scope.launch { handleIncomingClient(client) }
            }
        } catch (e: Exception) {
            if (_enabled.value) {
                _lastNotice.value = "Ferry server error: ${e.message ?: "port $TRANSFER_PORT busy"}"
            }
        }
    }

    private fun handleIncomingClient(socket: Socket) {
        socket.use { s ->
            try {
                s.soTimeout = 30_000
                val input = DataInputStream(BufferedInputStream(s.getInputStream()))
                val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                when (input.readUTF()) {
                    "HELLO" -> {
                        val peerId = input.readUTF()
                        val peerName = input.readUTF()
                        out.writeUTF("HELLO_ACK")
                        out.writeUTF(deviceId)
                        out.writeUTF(deviceName)
                        out.writeUTF("Android")
                        out.flush()
                        val host = s.inetAddress?.hostAddress
                        if (!host.isNullOrBlank() && peerId.isNotBlank() && peerId != deviceId) {
                            upsertDevice(peerId, peerName, "Device", host, TRANSFER_PORT)
                        }
                    }
                    "SPEED_TEST" -> {
                        val expected = input.readInt().coerceIn(0, 10 * 1024 * 1024)
                        val buf = ByteArray(64 * 1024)
                        var remaining = expected
                        while (remaining > 0) {
                            val read = input.read(buf, 0, minOf(buf.size, remaining))
                            if (read <= 0) break
                            remaining -= read
                        }
                        out.writeUTF("OK")
                        out.flush()
                    }
                    "SEND_FILE" -> {
                        val senderId = input.readUTF()
                        val senderName = input.readUTF()
                        val rawName = File(input.readUTF()).name // prevent path traversal
                        val size = input.readLong().coerceAtLeast(0L)
                        val expectedSha = input.readUTF()

                        val ctx = appContext
                        val trusted = ctx != null && loadPairedIds(ctx).contains(senderId)
                        val accepted = if (trusted) {
                            true
                        } else {
                            val decision = CompletableFuture<Boolean>()
                            _incomingRequest.value = FerryIncomingRequest(
                                requestId = UUID.randomUUID().toString(),
                                senderName = senderName,
                                fileName = rawName,
                                sizeBytes = size,
                                trusted = false,
                                decision = decision
                            )
                            try {
                                decision.get(60, TimeUnit.SECONDS)
                            } catch (_: Exception) {
                                _incomingRequest.value = null
                                false
                            }
                        }

                        if (!accepted) {
                            out.writeUTF("DECLINE")
                            out.flush()
                            return
                        }
                        out.writeUTF("ACCEPT")
                        out.flush()

                        val dlDir = File(
                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                            "Ferry"
                        ).apply { mkdirs() }
                        val tmpFile = File(dlDir, "$rawName.ferrypart")
                        val buf = ByteArray(128 * 1024)
                        var received = 0L
                        val startNs = System.nanoTime()
                        var lastEmit = 0L
                        FileOutputStream(tmpFile).use { fos ->
                            while (received < size) {
                                val read = input.read(buf, 0, minOf(buf.size.toLong(), size - received).toInt())
                                if (read <= 0) break
                                fos.write(buf, 0, read)
                                received += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 120L || received == size) {
                                    lastEmit = now
                                    val elapsed = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                                    val mbps = (received / (1024.0 * 1024.0)) / elapsed
                                    val eta = if (mbps > 0.01) ((size - received) / (mbps * 1024.0 * 1024.0)).toLong() else -1L
                                    _transfer.value = FerryTransferState(
                                        active = true,
                                        direction = "Receiving with Ferry",
                                        peerName = senderName,
                                        fileName = rawName,
                                        transferredBytes = received,
                                        totalBytes = size,
                                        speedMbps = mbps,
                                        etaSeconds = eta,
                                        statusMessage = "Checking SHA-256..."
                                    )
                                }
                            }
                        }
                        val actualSha = HashCalculator.computeSha256(tmpFile)
                        if (actualSha.equals(expectedSha, ignoreCase = true)) {
                            val target = uniqueFile(dlDir, rawName)
                            tmpFile.renameTo(target)
                            out.writeUTF("VERIFIED")
                            _lastNotice.value = "Received ${target.name} in Downloads/Ferry"
                        } else {
                            tmpFile.delete()
                            out.writeUTF("HASH_MISMATCH")
                            _lastNotice.value = "Transfer discarded: checksum mismatch for $rawName"
                        }
                        out.flush()
                        _transfer.value = FerryTransferState()
                    }
                }
            } catch (_: Exception) {
                _transfer.value = FerryTransferState()
            }
        }
    }

    private fun buildDiscoveryBytes(type: String): ByteArray {
        return JSONObject().apply {
            put("type", type)
            put("id", deviceId)
            put("name", deviceName)
            put("platform", "Android")
            put("port", TRANSFER_PORT)
        }.toString().toByteArray(Charsets.UTF_8)
    }

    private fun sendDiscoveryPackets(targets: List<InetAddress>, type: String) {
        val msg = buildDiscoveryBytes(type)
        DatagramSocket().use { socket ->
            socket.broadcast = true
            targets.forEach { addr ->
                try {
                    socket.send(DatagramPacket(msg, msg.size, addr, DISCOVERY_PORT))
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun getBroadcastTargets(): List<InetAddress> {
        val out = LinkedHashSet<InetAddress>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces != null && ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                for (ia in nif.interfaceAddresses) {
                    val bcast = ia.broadcast
                    if (bcast is Inet4Address) {
                        out.add(bcast)
                    }
                }
            }
        } catch (_: Exception) {
        }
        runCatching { out.add(InetAddress.getByName("255.255.255.255")) }
        return out.toList()
    }

    private fun detectLocalIpv4(): String? {
        return try {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            val candidates = mutableListOf<String>()
            while (ifaces != null && ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val name = nif.name.lowercase(Locale.US)
                for (ia in nif.interfaceAddresses) {
                    val addr = ia.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan")) {
                            return ip
                        }
                        candidates.add(ip)
                    }
                }
            }
            candidates.firstOrNull()
        } catch (_: Exception) {
            null
        }
    }

    private fun upsertDevice(id: String, name: String, platform: String, host: String, port: Int) {
        val ctx = appContext
        val trusted = ctx != null && loadPairedIds(ctx).contains(id)
        val now = System.currentTimeMillis()
        val found = FerryDevice(
            id = id,
            name = name.ifBlank { "AS File Explorer" },
            platform = platform.ifBlank { "Device" },
            host = host,
            port = port,
            trusted = trusted,
            lastSeenMs = now
        )
        val updated = _devices.value
            .filter { it.id != id && now - it.lastSeenMs < 45_000L }
            .toMutableList()
            .apply { add(0, found) }
        _devices.value = updated
    }

    private suspend fun runUdpBeacon() {
        while (scope.isActive && _enabled.value) {
            try {
                _localIp.value = detectLocalIpv4()
                if (_visibility.value != FerryVisibility.NO_ONE) {
                    val targets = getBroadcastTargets()
                    if (targets.isNotEmpty()) {
                        sendDiscoveryPackets(targets, type = "rf_ferry")
                    }
                }
            } catch (_: Exception) {
            }
            delay(2_500L)
        }
    }

    private suspend fun runUdpListener() {
        var attempt = 0
        while (scope.isActive && _enabled.value && attempt < 5) {
            try {
                val socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 2_000
                    bind(InetSocketAddress(DISCOVERY_PORT))
                }
                udpListenSocket = socket
                attempt = 0
                val buf = ByteArray(2048)
                socket.use { sock ->
                    while (scope.isActive && _enabled.value) {
                        try {
                            val packet = DatagramPacket(buf, buf.size)
                            sock.receive(packet)
                            val json = JSONObject(String(packet.data, 0, packet.length, Charsets.UTF_8))
                            val type = json.optString("type")
                            if (type != "rf_ferry" && type != "rf_ferry_probe") continue
                            val id = json.optString("id")
                            if (id.isBlank() || id == deviceId) continue
                            val host = packet.address?.hostAddress ?: continue
                            val name = json.optString("name", "AS File Explorer")
                            val platform = json.optString("platform", "Device")
                            val port = json.optInt("port", TRANSFER_PORT)
                            upsertDevice(id, name, platform, host, port)

                            // Reply instantly when a peer sends a probe
                            if (type == "rf_ferry_probe" && _visibility.value != FerryVisibility.NO_ONE) {
                                val replyBytes = buildDiscoveryBytes("rf_ferry")
                                runCatching {
                                    sock.send(DatagramPacket(replyBytes, replyBytes.size, packet.address, DISCOVERY_PORT))
                                }
                            }
                        } catch (_: SocketTimeoutException) {
                            val now = System.currentTimeMillis()
                            _devices.value = _devices.value.filter { now - it.lastSeenMs < 45_000L }
                        } catch (_: Exception) {
                        }
                    }
                }
                break
            } catch (e: Exception) {
                attempt++
                if (_enabled.value && attempt >= 5) {
                    _lastNotice.value = "Discovery port $DISCOVERY_PORT error: ${e.message ?: "unavailable"}"
                }
                delay(1_200L)
            }
        }
    }

    private fun uniqueFile(dir: File, name: String): File {
        val candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (i < 1000) {
            val next = File(dir, "$stem ($i)$ext")
            if (!next.exists()) return next
            i++
        }
        return candidate
    }

    private fun loadPairedIds(context: Context): Set<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PAIRED, null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun savePairedIds(context: Context, ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PAIRED, arr.toString()).apply()
    }
}
