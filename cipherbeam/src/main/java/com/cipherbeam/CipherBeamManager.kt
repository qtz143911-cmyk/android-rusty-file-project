package com.cipherbeam

import android.Manifest
import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pDevice
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class CipherBeamFileMeta(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String = "application/octet-stream"
)

data class CipherBeamOutgoingItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val sizeBytes: Long,
    val mimeType: String = "application/octet-stream",
    val file: File? = null,
    val uri: Uri? = null,
    val syntheticBytes: Long? = null
)

data class CipherBeamPeer(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = TransferProtocol.DEFAULT_PORT,
    val isManual: Boolean = false
) {
    val endpoint: String get() = "$host:$port"
}

data class CipherBeamIncomingRequest(
    val sessionId: String,
    val senderName: String,
    val senderIp: String,
    val files: List<CipherBeamFileMeta>,
    val totalBytes: Long,
    val verificationCode: String,
    val cipherSuite: String
)

enum class CipherBeamTransferStatus {
    IDLE, CONNECTING, HANDSHAKING, AWAITING_APPROVAL, TRANSFERRING, VERIFYING, COMPLETED, FAILED, CANCELLED
}

data class CipherBeamTransferState(
    val sessionId: String = "",
    val status: CipherBeamTransferStatus = CipherBeamTransferStatus.IDLE,
    val fileName: String = "",
    val fileIndex: Int = 1,
    val totalFiles: Int = 1,
    val peerName: String = "",
    val isSending: Boolean = true,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val averageBytesPerSecond: Double = 0.0,
    val peakBytesPerSecond: Double = 0.0,
    val etaSeconds: Long? = null,
    val verificationCode: String = "",
    val cipherSuite: String = "",
    val savedFilePath: String? = null,
    val message: String = ""
) {
    val isActive: Boolean
        get() = status == CipherBeamTransferStatus.CONNECTING ||
            status == CipherBeamTransferStatus.HANDSHAKING ||
            status == CipherBeamTransferStatus.AWAITING_APPROVAL ||
            status == CipherBeamTransferStatus.TRANSFERRING ||
            status == CipherBeamTransferStatus.VERIFYING

    val progress: Float
        get() = if (totalBytes > 0L) (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

private class FileReceiveSlot(expectedLanes: Int) {
    @Volatile var channel: FileChannel? = null
    @Volatile var checkpoint: ResumeCheckpoint? = null
    val checkpointCounter = AtomicLong(0L)
    val readySignal = CompletableDeferred<Boolean>()
    val laneFinished = ConcurrentHashMap<Int, CompletableDeferred<Boolean>>().apply {
        for (i in 0 until expectedLanes) put(i, CompletableDeferred())
    }

    fun prepare(ch: FileChannel?, cp: ResumeCheckpoint?) {
        channel = ch
        checkpoint = cp
        readySignal.complete(true)
    }

    fun recordChunkSaved(offset: Long, len: Int) {
        val cp = checkpoint ?: return
        cp.markChunkCompleted(offset, len)
        if (checkpointCounter.incrementAndGet() % 16L == 0L) cp.save()
    }

    fun completeLane(laneIdx: Int) {
        laneFinished[laneIdx]?.complete(true)
    }

    fun fail(error: Throwable) {
        readySignal.completeExceptionally(error)
        laneFinished.values.forEach { it.completeExceptionally(error) }
    }
}

private class ActiveReceiveSession(
    val sessionId: String,
    val laneAuthToken: String,
    val parentCipher: SessionCipher,
    val expectedLanes: Int,
    val totalBytesTransferred: AtomicLong = AtomicLong(0L)
) {
    private val laneSockets = ConcurrentHashMap<Int, Socket>()
    private val fileSlots = ConcurrentHashMap<Int, FileReceiveSlot>()

    fun registerLaneSocket(key: Int, socket: Socket) { laneSockets[key] = socket }
    fun unregisterLaneSocket(key: Int) { laneSockets.remove(key) }

    fun slotFor(fileIndex: Int): FileReceiveSlot =
        fileSlots.getOrPut(fileIndex) { FileReceiveSlot(expectedLanes) }

    fun removeSlot(fileIndex: Int) {
        fileSlots.remove(fileIndex)
    }

    fun failAllLanes(error: Throwable) {
        fileSlots.values.forEach { it.fail(error) }
        laneSockets.values.forEach { try { it.close() } catch (_: Exception) {} }
        laneSockets.clear()
    }
}

private data class StreamChunk(val buf: ByteArray, val length: Int)

/**
 * Wi-Fi Direct ONLY CipherBeam v2.3 engine singleton for AS File Explorer.
 *
 * - Zero local Wi-Fi / router / mDNS / LAN broadcast dependency.
 * - Direct device-to-device Wi-Fi P2P (WifiP2pManager, typically 192.168.49.1).
 * - Android 10+ instant QR pairing using real P2P group SSID + passphrase.
 * - Bidirectional PEER_ANNOUNCE so BOTH Host and Client can send & receive files.
 * - Native C++17 X25519 + ChaCha20-Poly1305 AEAD (16KB page-aligned libcipherbeam_native.so).
 * - 4x parallel TCP turbo lanes with per-file slot isolation (multi-file batch safe).
 * - BitSet crash-safe resume-from-offset (.part + .cbmmeta).
 * - Monotonic System.nanoTime() true AVERAGE SPEED + 1.0s sliding-window PEAK SPEED.
 * - dataSync Foreground Service + WifiLock (LOW_LATENCY) + PARTIAL_WAKE_LOCK.
 */
object CipherBeamManager {
    private const val TAG = "CipherBeamManager"
    private const val PREFS_NAME = "cipherbeam_module_prefs"
    private const val KEY_ENABLED = "p2p_enabled"
    private const val KEY_AUTO_ACCEPT = "p2p_auto_accept"
    private const val CHUNK_SIZE = 1024 * 1024      // 1 MB chunks
    private const val SOCKET_BUFFER = 4 * 1024 * 1024 // 4 MB TCP buffers
    private const val PARALLEL_LANES = 4

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val secureRandom = SecureRandom()
    private val cancelRequested = AtomicBoolean(false)
    private val activeDataSockets = ConcurrentHashMap<Int, Socket>()
    private val activeReceiveSessions = ConcurrentHashMap<String, ActiveReceiveSession>()
    private val peerMap = ConcurrentHashMap<String, CipherBeamPeer>()

    @Volatile private var appContext: Context? = null
    @Volatile private var wifiDirect: WifiDirectManager? = null
    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var activeSocket: Socket? = null
    @Volatile private var activeJob: Job? = null
    @Volatile private var pendingApproval: CompletableDeferred<Boolean>? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var deviceName: String = Build.MODEL?.takeIf { it.isNotBlank() }?.take(24) ?: "Android"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _autoAccept = MutableStateFlow(false)
    val autoAccept: StateFlow<Boolean> = _autoAccept.asStateFlow()

    private val _transfer = MutableStateFlow(CipherBeamTransferState())
    val transfer: StateFlow<CipherBeamTransferState> = _transfer.asStateFlow()

    private val _incomingRequest = MutableStateFlow<CipherBeamIncomingRequest?>(null)
    val incomingRequest: StateFlow<CipherBeamIncomingRequest?> = _incomingRequest.asStateFlow()

    private val _p2pPeers = MutableStateFlow<List<WifiP2pDevice>>(emptyList())
    val p2pPeers: StateFlow<List<WifiP2pDevice>> = _p2pPeers.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _connectedPeers = MutableStateFlow<List<CipherBeamPeer>>(emptyList())
    val connectedPeers: StateFlow<List<CipherBeamPeer>> = _connectedPeers.asStateFlow()

    private val _isGroupFormed = MutableStateFlow(false)
    val isGroupFormed: StateFlow<Boolean> = _isGroupFormed.asStateFlow()

    private val _isGroupOwner = MutableStateFlow(false)
    val isGroupOwner: StateFlow<Boolean> = _isGroupOwner.asStateFlow()

    private val _connectedHostIp = MutableStateFlow<String?>(null)
    val connectedHostIp: StateFlow<String?> = _connectedHostIp.asStateFlow()

    private val _p2pStatus = MutableStateFlow("Wi-Fi Direct standby")
    val p2pStatus: StateFlow<String> = _p2pStatus.asStateFlow()

    private val _thisDeviceName = MutableStateFlow(deviceName)
    val thisDeviceName: StateFlow<String> = _thisDeviceName.asStateFlow()

    private val _thisDeviceAddress = MutableStateFlow("")
    val thisDeviceAddress: StateFlow<String> = _thisDeviceAddress.asStateFlow()

    private val _connectedDevices = MutableStateFlow<List<String>>(emptyList())
    val connectedDevices: StateFlow<List<String>> = _connectedDevices.asStateFlow()

    private val _groupNetworkName = MutableStateFlow<String?>(null)
    val groupNetworkName: StateFlow<String?> = _groupNetworkName.asStateFlow()

    private val _groupPassphrase = MutableStateFlow<String?>(null)
    val groupPassphrase: StateFlow<String?> = _groupPassphrase.asStateFlow()

    private val _groupFrequencyMhz = MutableStateFlow<Int?>(null)
    val groupFrequencyMhz: StateFlow<Int?> = _groupFrequencyMhz.asStateFlow()

    private val _localP2pIp = MutableStateFlow("192.168.49.1")
    val localP2pIp: StateFlow<String> = _localP2pIp.asStateFlow()

    private val _lastNotice = MutableStateFlow<String?>(null)
    val lastNotice: StateFlow<String?> = _lastNotice.asStateFlow()

    val activeCryptoLabel: String get() = NativeBridge.engineLabel()

    val requiredP2pPermissions: Array<String>
        get() = wifiDirect?.requiredPermissions() ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }

    fun init(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedEnabled = prefs.getBoolean(KEY_ENABLED, false)
        _enabled.value = savedEnabled
        _autoAccept.value = prefs.getBoolean(KEY_AUTO_ACCEPT, false)

        val mgr = WifiDirectManager(
            context = ctx,
            onGroupConnected = { goIp, isGo ->
                val p2pIp = wifiDirect?.getP2pLocalIpv4() ?: goIp
                _localP2pIp.value = p2pIp
                startServer()
                if (isGo) {
                    _lastNotice.value = "Wi-Fi Direct Host ready ($goIp)"
                } else {
                    registerPeer(CipherBeamPeer("$goIp:${TransferProtocol.DEFAULT_PORT}", "Wi-Fi Direct Host", goIp))
                    _lastNotice.value = "Connected to Wi-Fi Direct Host ($goIp)"
                    scope.launch { announceSelfToHost(goIp) }
                }
            },
            onGroupDisconnected = {
                _localP2pIp.value = "192.168.49.1"
                peerMap.clear()
                _connectedPeers.value = emptyList()
                _lastNotice.value = "Wi-Fi Direct group closed."
            }
        )
        wifiDirect = mgr
        scope.launch { mgr.p2pPeers.collect { _p2pPeers.value = it } }
        scope.launch { mgr.isScanning.collect { _isScanning.value = it } }
        scope.launch { mgr.isGroupFormed.collect { _isGroupFormed.value = it } }
        scope.launch { mgr.isGroupOwner.collect { _isGroupOwner.value = it } }
        scope.launch { mgr.connectedHostIp.collect { _connectedHostIp.value = it } }
        scope.launch { mgr.statusText.collect { _p2pStatus.value = it } }
        scope.launch { mgr.thisDeviceName.collect { _thisDeviceName.value = it; deviceName = it } }
        scope.launch { mgr.thisDeviceAddress.collect { _thisDeviceAddress.value = it } }
        scope.launch { mgr.connectedDevices.collect { _connectedDevices.value = it } }
        scope.launch { mgr.groupNetworkName.collect { _groupNetworkName.value = it } }
        scope.launch { mgr.groupPassphrase.collect { _groupPassphrase.value = it } }
        scope.launch { mgr.groupFrequencyMhz.collect { _groupFrequencyMhz.value = it } }

        mgr.start()
        if (savedEnabled) {
            startServer()
        }
    }

    private fun registerPeer(peer: CipherBeamPeer) {
        peerMap[peer.host] = peer
        _connectedPeers.value = peerMap.values.sortedBy { it.name.lowercase() }
    }

    private suspend fun announceSelfToHost(hostIp: String) {
        repeat(4) { attempt ->
            try {
                Socket().use { sock ->
                    sock.tcpNoDelay = true
                    sock.connect(InetSocketAddress(hostIp, TransferProtocol.DEFAULT_PORT), 4_000)
                    val out = DataOutputStream(sock.getOutputStream())
                    TransferProtocol.writePlainHandshake(
                        out,
                        TransferProtocol.FrameType.PEER_ANNOUNCE,
                        JSONObject()
                            .put("deviceName", _thisDeviceName.value)
                            .put("port", TransferProtocol.DEFAULT_PORT)
                    )
                }
                return
            } catch (_: Exception) {
                delay(450L * (attempt + 1))
            }
        }
    }

    fun hasP2pPermission(): Boolean = wifiDirect?.hasRequiredPermissions() ?: false
    fun isLocationServiceEnabled(): Boolean = wifiDirect?.isLocationServiceEnabled() ?: true
    fun isWifiRadioEnabled(): Boolean = wifiDirect?.isWifiRadioEnabled() ?: true
    fun refreshP2pState() { wifiDirect?.refreshDeviceState() }

    fun setAutoAccept(enabled: Boolean) {
        _autoAccept.value = enabled
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putBoolean(KEY_AUTO_ACCEPT, enabled)?.apply()
    }

    fun setEnabled(context: Context, on: Boolean) {
        init(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, on).apply()
        _enabled.value = on
        if (on) {
            startServer()
            wifiDirect?.refreshDeviceState()
        } else {
            cancelTransfer()
            stopServer()
            wifiDirect?.disconnectGroup()
        }
    }

    fun hostP2pGroup() {
        val ctx = appContext ?: return
        if (!_enabled.value) setEnabled(ctx, true)
        startServer()
        wifiDirect?.createGroup()
    }

    fun scanP2p(resetFirst: Boolean = true) {
        val ctx = appContext ?: return
        if (!_enabled.value) setEnabled(ctx, true)
        startServer()
        wifiDirect?.discoverPeers(resetFirst = resetFirst)
    }

    fun connectP2pDevice(device: WifiP2pDevice) {
        val ctx = appContext ?: return
        if (!_enabled.value) setEnabled(ctx, true)
        startServer()
        wifiDirect?.connectToDevice(device.deviceAddress, device.deviceName.ifBlank { device.deviceAddress })
    }

    fun connectByQrText(raw: String): Boolean {
        val payload = QrPairingCodec.decodeP2p(raw) ?: run {
            _lastNotice.value = "Invalid CipherBeam Wi-Fi Direct QR code."
            return false
        }
        val ctx = appContext ?: return false
        if (!_enabled.value) setEnabled(ctx, true)
        startServer()
        wifiDirect?.connectByQrPayload(payload)
        _lastNotice.value = "Pairing Wi-Fi Direct with ${payload.deviceName}…"
        return true
    }

    fun disconnectP2p() {
        wifiDirect?.disconnectGroup()
    }

    fun clearNotice() { _lastNotice.value = null }

    fun respondIncoming(accepted: Boolean) {
        pendingApproval?.complete(accepted)
        pendingApproval = null
        _incomingRequest.value = null
    }

    fun cancelTransfer() {
        cancelRequested.set(true)
        pendingApproval?.complete(false)
        pendingApproval = null
        _incomingRequest.value = null
        try { activeSocket?.close() } catch (_: Exception) {}
        activeDataSockets.values.forEach { try { it.close() } catch (_: Exception) {} }
        activeDataSockets.clear()
        activeReceiveSessions.values.forEach { it.failAllLanes(CancellationException("Cancelled")) }
        activeJob?.cancel()
        releaseLocks()
        appContext?.let { TransferForegroundService.stop(it) }
        _transfer.update { if (it.isActive) it.copy(status = CipherBeamTransferStatus.CANCELLED, message = "Cancelled") else it }
    }

    fun dismissTransfer() {
        if (!_transfer.value.isActive) _transfer.value = CipherBeamTransferState()
    }

    fun getPairingUri(): String = QrPairingCodec.encodeP2p(
        deviceName = _thisDeviceName.value,
        macAddress = _thisDeviceAddress.value,
        ssid = _groupNetworkName.value.orEmpty(),
        passphrase = _groupPassphrase.value.orEmpty(),
        hostIp = _connectedHostIp.value ?: if (_isGroupOwner.value) "192.168.49.1" else "",
        port = TransferProtocol.DEFAULT_PORT
    )

    fun resolveUris(context: Context, uris: List<Uri>): List<CipherBeamOutgoingItem> {
        val resolver = context.contentResolver
        return uris.mapNotNull { uri ->
            var displayName = "file_${System.currentTimeMillis()}"
            var sizeBytes = 0L
            try {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                if (sizeBytes <= 0L) {
                    resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > 0L) sizeBytes = afd.length
                    }
                }
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                CipherBeamOutgoingItem(
                    name = ResumeCheckpoint.sanitizeName(displayName),
                    sizeBytes = sizeBytes,
                    mimeType = mime,
                    uri = uri
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun itemFromFile(file: File): CipherBeamOutgoingItem = CipherBeamOutgoingItem(
        name = ResumeCheckpoint.sanitizeName(file.name),
        sizeBytes = file.length(),
        file = file
    )

    fun defaultTargetPeer(): CipherBeamPeer? {
        if (_connectedPeers.value.isNotEmpty()) {
            return _connectedPeers.value.first()
        }
        if (_isGroupFormed.value && !_isGroupOwner.value) {
            val host = _connectedHostIp.value
            if (!host.isNullOrBlank()) {
                return CipherBeamPeer("$host:${TransferProtocol.DEFAULT_PORT}", "Wi-Fi Direct Host", host)
            }
        }
        return null
    }

    fun sendFile(file: File, targetHost: String? = null) {
        if (!file.exists() || !file.isFile) {
            _lastNotice.value = "File not found: ${file.name}"
            return
        }
        sendItems(listOf(itemFromFile(file)), targetHost)
    }

    fun sendItems(items: List<CipherBeamOutgoingItem>, targetHost: String? = null) {
        if (items.isEmpty()) {
            _lastNotice.value = "Select at least one file first."
            return
        }
        val targetPeer = if (!targetHost.isNullOrBlank()) {
            val h = targetHost.trim()
            peerMap[h] ?: CipherBeamPeer("$h:${TransferProtocol.DEFAULT_PORT}", h, h)
        } else {
            defaultTargetPeer()
        }
        if (targetPeer == null) {
            _lastNotice.value = "Connect to a Wi-Fi Direct peer first (Scan QR or Connect)."
            return
        }
        if (_transfer.value.isActive) return
        cancelRequested.set(false)
        activeJob = scope.launch {
            performSendBatch(targetPeer, items, isLoopback = false)
        }
    }

    fun testDirectLoopback(payloadMb: Int = 32) {
        if (_transfer.value.isActive) return
        startServer()
        cancelRequested.set(false)
        activeJob = scope.launch {
            delay(150L)
            val bytes = payloadMb * 1024L * 1024L
            performSendBatch(
                peer = CipherBeamPeer("loopback", "Direct Self-Test", "127.0.0.1", TransferProtocol.DEFAULT_PORT),
                items = listOf(
                    CipherBeamOutgoingItem(
                        name = "cipherbeam_p2p_test_${payloadMb}MB.bin",
                        sizeBytes = bytes,
                        syntheticBytes = bytes
                    )
                ),
                isLoopback = true
            )
        }
    }

    private fun startServer() {
        if (serverSocket != null && serverSocket?.isClosed == false) return
        scope.launch {
            try {
                val ss = ServerSocket().apply {
                    reuseAddress = true
                    receiveBufferSize = SOCKET_BUFFER
                    bind(InetSocketAddress(TransferProtocol.DEFAULT_PORT), 32)
                }
                serverSocket = ss
                while (!ss.isClosed) {
                    val client = ss.accept()
                    scope.launch { handleIncoming(client) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Server socket stopped", e)
            }
        }
    }

    private fun stopServer() {
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
    }

    private fun acquireLocks() {
        val ctx = appContext ?: return
        try {
            val wm = ctx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiLock == null && wm != null) {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "CipherBeam:P2PLock").apply { setReferenceCounted(false) }
            }
            if (wifiLock?.isHeld == false) wifiLock?.acquire()
        } catch (_: Exception) {}
        try {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (wakeLock == null && pm != null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CipherBeam:P2PWake").apply { setReferenceCounted(false) }
            }
            if (wakeLock?.isHeld == false) wakeLock?.acquire(30 * 60 * 1000L)
        } catch (_: Exception) {}
    }

    private fun releaseLocks() {
        try { if (wifiLock?.isHeld == true) wifiLock?.release() } catch (_: Exception) {}
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) {}
    }

    private fun tuneSocket(socket: Socket, isControl: Boolean) {
        try {
            socket.sendBufferSize = SOCKET_BUFFER
            socket.receiveBufferSize = SOCKET_BUFFER
            socket.tcpNoDelay = isControl
            socket.trafficClass = 0x08
            socket.keepAlive = true
            socket.soTimeout = if (isControl) 0 else 45_000
        } catch (_: Exception) {}
    }

    private fun getReceiveDir(): File {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CipherBeam")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private suspend fun performSendBatch(
        peer: CipherBeamPeer,
        items: List<CipherBeamOutgoingItem>,
        isLoopback: Boolean
    ) {
        val ctx = appContext ?: return
        acquireLocks()
        val sessionId = UUID.randomUUID().toString().take(8)
        val grandTotalBytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val totalSent = AtomicLong(0L)
        val totalResumeSkipped = AtomicLong(0L)
        var peakBps = 0.0
        var socket: Socket? = null

        _transfer.value = CipherBeamTransferState(
            sessionId = sessionId,
            status = CipherBeamTransferStatus.CONNECTING,
            fileName = items.first().name,
            fileIndex = 1,
            totalFiles = items.size,
            peerName = peer.name,
            isSending = true,
            totalBytes = grandTotalBytes,
            message = "Connecting over Wi-Fi Direct…"
        )
        TransferForegroundService.startOrUpdate(ctx, "Sending ${items.size} file(s)", "Connecting over Wi-Fi Direct…", -1)

        try {
            socket = Socket()
            activeSocket = socket
            tuneSocket(socket, isControl = true)
            socket.connect(InetSocketAddress(peer.host, peer.port), 12_000)

            val input = DataInputStream(BufferedInputStream(socket.getInputStream(), 256 * 1024))
            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream(), 256 * 1024))

            val keyExchange = EphemeralKeyExchange()
            val salt = ByteArray(32).also { secureRandom.nextBytes(it) }
            val clientHello = JSONObject()
                .put("version", TransferProtocol.PROTOCOL_VERSION)
                .put("deviceName", deviceName)
                .put("crypto", keyExchange.suite.wireId)
                .put("pubKey", keyExchange.publicKeyBase64)
                .put("salt", android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP))
                .put("loopback", isLoopback)
                .put("parallelLanes", PARALLEL_LANES)
            TransferProtocol.writePlainHandshake(output, TransferProtocol.FrameType.CLIENT_HELLO, clientHello)

            val (helloType, serverHello) = TransferProtocol.readPlainHandshake(input)
            if (helloType != TransferProtocol.FrameType.SERVER_HELLO) throw IOException("Bad handshake")
            val serverLanes = serverHello.optInt("parallelLanes", 1)
            val serverPubKey = serverHello.getString("pubKey")
            val serverName = serverHello.optString("deviceName", peer.name)
            val cipher = keyExchange.deriveSessionCipher(serverPubKey, true, salt)
            val negotiatedLanes = if (grandTotalBytes >= 4L * 1024 * 1024) minOf(PARALLEL_LANES, serverLanes).coerceIn(1, 8) else 1
            val suiteLabel = "${if (cipher.suite == CryptoSuite.X25519_CHACHA20_POLY1305) "X25519·ChaCha20" else "AES-256-GCM"} · ${negotiatedLanes}x P2P"

            val manifestFiles = items.map { CipherBeamFileMeta(it.id, it.name, it.sizeBytes, it.mimeType) }
            val manifest = TransferProtocol.buildManifestJson(sessionId, deviceName, manifestFiles, negotiatedLanes)
            TransferProtocol.writeEncryptedJson(output, cipher, TransferProtocol.FrameType.TRANSFER_MANIFEST, manifest)

            _transfer.update {
                it.copy(
                    status = CipherBeamTransferStatus.AWAITING_APPROVAL,
                    peerName = serverName,
                    verificationCode = cipher.verificationCode,
                    cipherSuite = suiteLabel,
                    message = "Waiting for peer accept (SAS ${cipher.verificationCode})…"
                )
            }

            val (decType, decJson) = TransferProtocol.readEncryptedJson(input, cipher)
            if (decType != TransferProtocol.FrameType.TRANSFER_ACCEPT) {
                throw IOException(decJson.optString("reason", "Transfer declined"))
            }
            val resumeOffsets = decJson.optJSONObject("resumeOffsets")
            val token = if (negotiatedLanes > 1) cipher.deriveLaneAuthTokenHex() else ""

            val startNanos = System.nanoTime()
            var telemetryRunning = true
            val telemetryJob = scope.launch {
                val window = ArrayDeque<Pair<Long, Long>>().apply { addLast(startNanos to 0L) }
                while (telemetryRunning && !cancelRequested.get()) {
                    delay(200L)
                    val nowNanos = System.nanoTime()
                    val sent = totalSent.get()
                    val netSent = (sent - totalResumeSkipped.get()).coerceAtLeast(0L)
                    val elapsedSec = ((nowNanos - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
                    val avgBps = netSent / elapsedSec
                    window.addLast(nowNanos to netSent)
                    while (window.size > 2 && (nowNanos - window.first().first) > 1_200_000_000L) window.removeFirst()
                    val oldest = window.first()
                    val wDt = (nowNanos - oldest.first) / 1_000_000_000.0
                    val wBps = if (wDt >= 0.4) (netSent - oldest.second).coerceAtLeast(0L) / wDt else avgBps
                    if (elapsedSec >= 1.5 && wDt >= 0.8) peakBps = maxOf(peakBps, wBps)
                    val eta = if (avgBps > 1.0) ((grandTotalBytes - sent).coerceAtLeast(0L) / avgBps).toLong() else null
                    val pct = if (grandTotalBytes > 0L) ((sent * 100L) / grandTotalBytes).toInt().coerceIn(0, 100) else 0
                    _transfer.update {
                        it.copy(
                            status = CipherBeamTransferStatus.TRANSFERRING,
                            bytesTransferred = sent,
                            averageBytesPerSecond = avgBps,
                            peakBytesPerSecond = peakBps,
                            etaSeconds = eta
                        )
                    }
                    TransferForegroundService.startOrUpdate(
                        ctx,
                        "Sending (${items.size} file${if (items.size > 1) "s" else ""}) $pct%",
                        "%.1f MB/s avg · $serverName".format(avgBps / 1_048_576.0),
                        pct
                    )
                }
            }

            try {
                items.forEachIndexed { fileIndex, item ->
                    if (cancelRequested.get()) throw CancellationException("Cancelled")
                    val useMultiLane = negotiatedLanes > 1 && item.sizeBytes >= 4L * 1024 * 1024
                    val resumeOffset = if (!isLoopback && useMultiLane) {
                        (resumeOffsets?.optLong(ResumeCheckpoint.keyFor(item.name, item.sizeBytes), 0L) ?: 0L)
                            .coerceIn(0L, item.sizeBytes)
                    } else 0L
                    if (resumeOffset > 0L) {
                        totalSent.addAndGet(resumeOffset)
                        totalResumeSkipped.addAndGet(resumeOffset)
                    }

                    val headerJson = JSONObject()
                        .put("id", item.id)
                        .put("fileIndex", fileIndex)
                        .put("name", item.name)
                        .put("size", item.sizeBytes)
                        .put("mime", item.mimeType)
                        .put("chunkSize", CHUNK_SIZE)
                        .put("resumeOffset", resumeOffset)
                        .put("lanes", if (useMultiLane) negotiatedLanes else 1)
                    TransferProtocol.writeEncryptedJson(output, cipher, TransferProtocol.FrameType.FILE_HEADER, headerJson)

                    _transfer.update {
                        it.copy(
                            fileName = item.name,
                            fileIndex = fileIndex + 1,
                            totalFiles = items.size,
                            message = if (resumeOffset > 0L) {
                                "Resuming ${item.name} from ${resumeOffset / (1024 * 1024)} MB"
                            } else {
                                "Beaming (${if (useMultiLane) negotiatedLanes else 1} lane${if (useMultiLane) "s" else ""}) ${item.name}"
                            }
                        )
                    }

                    if (useMultiLane) {
                        sendMultiLane(ctx, peer, sessionId, fileIndex, token, cipher, item, negotiatedLanes, resumeOffset, totalSent)
                    } else {
                        sendSingleLane(ctx, output, cipher, item, totalSent)
                    }

                    TransferProtocol.writeEncryptedJson(
                        output, cipher, TransferProtocol.FrameType.FILE_COMPLETE,
                        JSONObject().put("gcmVerified", true).put("bytes", item.sizeBytes)
                    )
                }
            } finally {
                telemetryRunning = false
                telemetryJob.cancel()
            }

            val (doneType, _) = TransferProtocol.readEncryptedJson(input, cipher)
            if (doneType != TransferProtocol.FrameType.BATCH_COMPLETE) throw IOException("Verification incomplete")

            val finalSec = ((System.nanoTime() - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
            val finalAvg = (totalSent.get() - totalResumeSkipped.get()).coerceAtLeast(0L) / finalSec
            _transfer.update {
                it.copy(
                    status = CipherBeamTransferStatus.COMPLETED,
                    bytesTransferred = grandTotalBytes,
                    averageBytesPerSecond = finalAvg,
                    peakBytesPerSecond = maxOf(peakBps, finalAvg),
                    etaSeconds = 0L,
                    message = "Sent ${items.size} file(s) · %.2f MB/s avg".format(finalAvg / 1_048_576.0)
                )
            }
            _lastNotice.value = "Sent ${items.size} file(s) (%.2f MB/s avg)".format(finalAvg / 1_048_576.0)
        } catch (e: Exception) {
            val msg = e.message ?: "Transfer failed"
            _transfer.update {
                it.copy(
                    status = if (cancelRequested.get()) CipherBeamTransferStatus.CANCELLED else CipherBeamTransferStatus.FAILED,
                    message = msg
                )
            }
            _lastNotice.value = msg
        } finally {
            activeSocket = null
            activeDataSockets.values.forEach { try { it.close() } catch (_: Exception) {} }
            activeDataSockets.clear()
            try { socket?.close() } catch (_: Exception) {}
            releaseLocks()
            TransferForegroundService.stop(ctx)
        }
    }

    private suspend fun sendMultiLane(
        ctx: Context,
        peer: CipherBeamPeer,
        sessionId: String,
        fileIndex: Int,
        authToken: String,
        parentCipher: SessionCipher,
        item: CipherBeamOutgoingItem,
        lanes: Int,
        startOffset: Long,
        totalSent: AtomicLong
    ) = coroutineScope {
        val totalSize = item.sizeBytes
        val nextOffset = AtomicLong(startOffset)
        val syntheticPattern = if (item.syntheticBytes != null) ByteArray(CHUNK_SIZE).also { secureRandom.nextBytes(it) } else null

        val pfd = if (item.file == null && item.uri != null) {
            try { ctx.contentResolver.openFileDescriptor(item.uri, "r") } catch (_: Exception) { null }
        } else null
        val fis = when {
            item.file != null -> FileInputStream(item.file)
            pfd != null -> FileInputStream(pfd.fileDescriptor)
            else -> null
        }
        val channel = fis?.channel
        val fallbackChannel = if (item.syntheticBytes == null && channel == null && item.uri != null) {
            Channel<StreamChunk>(capacity = lanes * 2)
        } else null

        val readerJob = if (fallbackChannel != null) {
            launch(Dispatchers.IO) {
                try {
                    ctx.contentResolver.openInputStream(item.uri!!)?.use { stream ->
                        var skipped = 0L
                        while (skipped < startOffset) {
                            val s = stream.skip(startOffset - skipped)
                            if (s <= 0L) break
                            skipped += s
                        }
                        var offset = skipped
                        while (true) {
                            if (cancelRequested.get()) throw CancellationException("Cancelled")
                            val buf = ByteArray(TransferProtocol.STRIPE_OFFSET_BYTES + CHUNK_SIZE)
                            var filled = 0
                            while (filled < CHUNK_SIZE) {
                                val r = stream.read(buf, TransferProtocol.STRIPE_OFFSET_BYTES + filled, CHUNK_SIZE - filled)
                                if (r <= 0) break
                                filled += r
                            }
                            if (filled <= 0) break
                            TransferProtocol.writeLongBE(buf, 0, offset)
                            fallbackChannel.send(StreamChunk(buf, filled))
                            offset += filled
                        }
                    }
                } finally {
                    fallbackChannel.close()
                }
            }
        } else null

        try {
            val jobs = (0 until lanes).map { laneIdx ->
                async(Dispatchers.IO) {
                    val ls = Socket()
                    val socketKey = fileIndex * 100 + laneIdx
                    activeDataSockets[socketKey] = ls
                    val laneCipher = parentCipher.deriveLaneCipher(laneIdx)
                    val plainBuf = ByteArray(TransferProtocol.STRIPE_OFFSET_BYTES + CHUNK_SIZE)
                    val wireBuf = ByteArray(TransferProtocol.FRAME_HEADER_BYTES + TransferProtocol.STRIPE_OFFSET_BYTES + CHUNK_SIZE + TransferProtocol.GCM_TAG_BYTES)
                    val readByteBuf = ByteBuffer.wrap(plainBuf)
                    try {
                        tuneSocket(ls, isControl = false)
                        ls.connect(InetSocketAddress(peer.host, peer.port), 12_000)
                        val out = DataOutputStream(ls.getOutputStream())
                        TransferProtocol.writePlainHandshake(
                            out, TransferProtocol.FrameType.DATA_LANE_HELLO,
                            JSONObject()
                                .put("sessionId", sessionId)
                                .put("fileIndex", fileIndex)
                                .put("laneIndex", laneIdx)
                                .put("authToken", authToken)
                        )
                        if (fallbackChannel != null) {
                            for (chunk in fallbackChannel) {
                                if (cancelRequested.get()) throw CancellationException("Cancelled")
                                TransferProtocol.writeEncryptedFrameFast(
                                    out, laneCipher, TransferProtocol.FrameType.FILE_CHUNK_STRIPED,
                                    chunk.buf, 0, TransferProtocol.STRIPE_OFFSET_BYTES + chunk.length, wireBuf
                                )
                                totalSent.addAndGet(chunk.length.toLong())
                            }
                        } else {
                            while (true) {
                                if (cancelRequested.get()) throw CancellationException("Cancelled")
                                val offset = nextOffset.getAndAdd(CHUNK_SIZE.toLong())
                                if (offset >= totalSize) break
                                val toSend = minOf(CHUNK_SIZE.toLong(), totalSize - offset).toInt()
                                TransferProtocol.writeLongBE(plainBuf, 0, offset)
                                if (syntheticPattern != null) {
                                    System.arraycopy(syntheticPattern, 0, plainBuf, TransferProtocol.STRIPE_OFFSET_BYTES, toSend)
                                } else if (channel != null) {
                                    var rTotal = 0
                                    while (rTotal < toSend) {
                                        readByteBuf.clear()
                                        readByteBuf.position(TransferProtocol.STRIPE_OFFSET_BYTES + rTotal)
                                        readByteBuf.limit(TransferProtocol.STRIPE_OFFSET_BYTES + toSend)
                                        val r = channel.read(readByteBuf, offset + rTotal)
                                        if (r <= 0) break
                                        rTotal += r
                                    }
                                    if (rTotal <= 0) break
                                    TransferProtocol.writeEncryptedFrameFast(
                                        out, laneCipher, TransferProtocol.FrameType.FILE_CHUNK_STRIPED,
                                        plainBuf, 0, TransferProtocol.STRIPE_OFFSET_BYTES + rTotal, wireBuf
                                    )
                                    totalSent.addAndGet(rTotal.toLong())
                                    continue
                                }
                                TransferProtocol.writeEncryptedFrameFast(
                                    out, laneCipher, TransferProtocol.FrameType.FILE_CHUNK_STRIPED,
                                    plainBuf, 0, TransferProtocol.STRIPE_OFFSET_BYTES + toSend, wireBuf
                                )
                                totalSent.addAndGet(toSend.toLong())
                            }
                        }
                        out.flush()
                        TransferProtocol.writeEncryptedJson(out, laneCipher, TransferProtocol.FrameType.LANE_COMPLETE, JSONObject())
                    } finally {
                        activeDataSockets.remove(socketKey)
                        try { ls.close() } catch (_: Exception) {}
                    }
                }
            }
            jobs.awaitAll()
            readerJob?.join()
        } finally {
            try { channel?.close() } catch (_: Exception) {}
            try { fis?.close() } catch (_: Exception) {}
            try { pfd?.close() } catch (_: Exception) {}
        }
    }

    private fun sendSingleLane(
        ctx: Context,
        output: DataOutputStream,
        cipher: SessionCipher,
        item: CipherBeamOutgoingItem,
        totalSent: AtomicLong
    ) {
        val plainBuf = ByteArray(CHUNK_SIZE)
        val wireBuf = ByteArray(TransferProtocol.FRAME_HEADER_BYTES + CHUNK_SIZE + TransferProtocol.GCM_TAG_BYTES)
        if (item.syntheticBytes != null) {
            secureRandom.nextBytes(plainBuf)
            var rem = item.syntheticBytes
            while (rem > 0L) {
                val n = minOf(CHUNK_SIZE.toLong(), rem).toInt()
                TransferProtocol.writeEncryptedFrameFast(output, cipher, TransferProtocol.FrameType.FILE_CHUNK, plainBuf, 0, n, wireBuf)
                rem -= n
                totalSent.addAndGet(n.toLong())
            }
        } else {
            val stream = item.file?.let { FileInputStream(it) }
                ?: item.uri?.let { ctx.contentResolver.openInputStream(it) }
                ?: throw IOException("Unable to open ${item.name}")
            stream.use { s ->
                while (true) {
                    val n = s.read(plainBuf)
                    if (n <= 0) break
                    TransferProtocol.writeEncryptedFrameFast(output, cipher, TransferProtocol.FrameType.FILE_CHUNK, plainBuf, 0, n, wireBuf)
                    totalSent.addAndGet(n.toLong())
                }
            }
        }
        output.flush()
    }

    private suspend fun handleIncoming(socket: Socket) {
        try {
            tuneSocket(socket, isControl = true)
            val input = DataInputStream(BufferedInputStream(socket.getInputStream(), 1024 * 1024))
            val (type, json) = TransferProtocol.readPlainHandshake(input)
            when (type) {
                TransferProtocol.FrameType.PEER_ANNOUNCE -> {
                    val host = socket.inetAddress?.hostAddress
                    val port = json.optInt("port", TransferProtocol.DEFAULT_PORT)
                    val name = json.optString("deviceName", host ?: "Wi-Fi Direct Peer")
                    if (!host.isNullOrBlank() && host != "127.0.0.1") {
                        registerPeer(CipherBeamPeer("$host:$port", name, host, port))
                        _lastNotice.value = "$name connected via Wi-Fi Direct"
                    }
                    socket.close()
                }
                TransferProtocol.FrameType.DATA_LANE_HELLO -> handleDataLane(socket, input, json)
                TransferProtocol.FrameType.CLIENT_HELLO -> handleControlSession(socket, input, json)
                else -> socket.close()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Incoming handler ended", e)
            try { socket.close() } catch (_: Exception) {}
        }
    }

    private suspend fun handleDataLane(socket: Socket, input: DataInputStream, json: JSONObject) {
        val sessionId = json.optString("sessionId", "")
        val fileIndex = json.optInt("fileIndex", 0)
        val laneIdx = json.optInt("laneIndex", -1)
        val token = json.optString("authToken", "")
        val session = activeReceiveSessions[sessionId] ?: throw SecurityException("Unknown session")
        if (token.isEmpty() || token != session.laneAuthToken) throw SecurityException("Bad token")
        tuneSocket(socket, isControl = false)
        val socketKey = fileIndex * 100 + laneIdx
        session.registerLaneSocket(socketKey, socket)
        val slot = session.slotFor(fileIndex)
        slot.readySignal.await()
        val laneCipher = session.parentCipher.deriveLaneCipher(laneIdx)
        val maxPayload = TransferProtocol.STRIPE_OFFSET_BYTES + 2 * 1024 * 1024
        val wireBuf = ByteArray(maxPayload + TransferProtocol.GCM_TAG_BYTES)
        val plainBuf = ByteArray(maxPayload)
        val writeBuf = ByteBuffer.wrap(plainBuf)
        try {
            while (true) {
                val (ft, plainLen) = TransferProtocol.readEncryptedFrameFast(input, laneCipher, wireBuf, plainBuf)
                if (ft == TransferProtocol.FrameType.FILE_CHUNK_STRIPED) {
                    val offset = TransferProtocol.readLongBE(plainBuf, 0)
                    val len = plainLen - TransferProtocol.STRIPE_OFFSET_BYTES
                    val ch = slot.channel
                    if (ch != null && len > 0) {
                        var w = 0
                        while (w < len) {
                            writeBuf.clear()
                            writeBuf.position(TransferProtocol.STRIPE_OFFSET_BYTES + w)
                            writeBuf.limit(TransferProtocol.STRIPE_OFFSET_BYTES + len)
                            w += ch.write(writeBuf, offset + w)
                        }
                        slot.recordChunkSaved(offset, len)
                    }
                    session.totalBytesTransferred.addAndGet(len.toLong())
                } else if (ft == TransferProtocol.FrameType.LANE_COMPLETE) {
                    slot.completeLane(laneIdx)
                    break
                } else {
                    throw IOException("Unexpected lane frame: $ft")
                }
            }
        } catch (e: Exception) {
            session.failAllLanes(e)
            throw e
        } finally {
            session.unregisterLaneSocket(socketKey)
            try { socket.close() } catch (_: Exception) {}
        }
    }

    private suspend fun handleControlSession(socket: Socket, input: DataInputStream, hello: JSONObject) {
        val ctx = appContext ?: return
        acquireLocks()
        var activeSession: ActiveReceiveSession? = null
        var tempFile: File? = null
        var checkpoint: ResumeCheckpoint? = null
        val sessionId = UUID.randomUUID().toString().take(8)
        val remoteHost = socket.inetAddress?.hostAddress
        val isLoopback = hello.optBoolean("loopback", false) && (remoteHost == "127.0.0.1")
        try {
            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream(), 256 * 1024))
            val senderName = hello.optString("deviceName", remoteHost ?: "Peer")
            if (!isLoopback && !remoteHost.isNullOrBlank()) {
                registerPeer(CipherBeamPeer("$remoteHost:${TransferProtocol.DEFAULT_PORT}", senderName, remoteHost))
            }
            val clientLanes = hello.optInt("parallelLanes", 1)
            val lanes = minOf(clientLanes, PARALLEL_LANES).coerceIn(1, 8)
            val clientCrypto = CryptoSuite.fromWireId(hello.optString("crypto", ""))
            val chosenSuite = if (clientCrypto == CryptoSuite.X25519_CHACHA20_POLY1305 && NativeBridge.isLoaded) {
                CryptoSuite.X25519_CHACHA20_POLY1305
            } else {
                CryptoSuite.AES_256_GCM
            }
            val salt = android.util.Base64.decode(hello.getString("salt"), android.util.Base64.NO_WRAP)
            val kx = EphemeralKeyExchange(chosenSuite)
            TransferProtocol.writePlainHandshake(
                output, TransferProtocol.FrameType.SERVER_HELLO,
                JSONObject()
                    .put("version", TransferProtocol.PROTOCOL_VERSION)
                    .put("deviceName", deviceName)
                    .put("crypto", chosenSuite.wireId)
                    .put("pubKey", kx.publicKeyBase64)
                    .put("parallelLanes", lanes)
            )
            val cipher = kx.deriveSessionCipher(hello.getString("pubKey"), false, salt)
            val suiteLabel = "${if (chosenSuite == CryptoSuite.X25519_CHACHA20_POLY1305) "X25519·ChaCha20" else "AES-256-GCM"} · ${lanes}x P2P"

            val (mType, mJson) = TransferProtocol.readEncryptedJson(input, cipher)
            if (mType != TransferProtocol.FrameType.TRANSFER_MANIFEST) throw IOException("Expected manifest")
            val sid = mJson.optString("sessionId", sessionId)
            val mLanes = mJson.optInt("parallelLanes", 1).coerceIn(1, 8)
            val files = TransferProtocol.parseManifestFiles(mJson)
            val totalBytes = files.sumOf { it.sizeBytes }

            val accepted = if (isLoopback || _autoAccept.value) true else {
                val def = CompletableDeferred<Boolean>()
                pendingApproval = def
                _incomingRequest.value = CipherBeamIncomingRequest(
                    sid, senderName, remoteHost ?: "p2p", files, totalBytes, cipher.verificationCode, suiteLabel
                )
                def.await()
            }
            if (!accepted) {
                TransferProtocol.writeEncryptedJson(output, cipher, TransferProtocol.FrameType.TRANSFER_DECLINE, JSONObject())
                return
            }

            val receiveDir = getReceiveDir()
            val resumeOffsets = JSONObject()
            if (!isLoopback) {
                for (f in files) {
                    val cp = ResumeCheckpoint.loadIfMatching(receiveDir, f.name, f.sizeBytes, CHUNK_SIZE)
                    val off = cp?.contiguousResumeOffset() ?: 0L
                    if (off > 0L) resumeOffsets.put(ResumeCheckpoint.keyFor(f.name, f.sizeBytes), off)
                }
            }

            activeSession = ActiveReceiveSession(sid, cipher.deriveLaneAuthTokenHex(), cipher, mLanes)
            activeReceiveSessions[sid] = activeSession
            TransferProtocol.writeEncryptedJson(
                output, cipher, TransferProtocol.FrameType.TRANSFER_ACCEPT,
                JSONObject().put("ok", true).put("resumeOffsets", resumeOffsets)
            )

            val totalResumeSkipped = AtomicLong(0L)
            val startNanos = System.nanoTime()
            var peakBps = 0.0
            var telemetryRunning = true
            val telemetryJob = if (!isLoopback) {
                scope.launch {
                    val window = ArrayDeque<Pair<Long, Long>>().apply { addLast(startNanos to 0L) }
                    var lastBytes = 0L
                    var lastNanos = startNanos
                    while (telemetryRunning) {
                        delay(200L)
                        val now = System.nanoTime()
                        val rec = activeSession.totalBytesTransferred.get()
                        val netRec = (rec - totalResumeSkipped.get()).coerceAtLeast(0L)
                        if (rec > lastBytes) { lastBytes = rec; lastNanos = now }
                        else if (now - lastNanos > 45_000_000_000L) {
                            activeSession.failAllLanes(IOException("Transfer stalled for 45s"))
                            break
                        }
                        val sec = ((now - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
                        val avg = netRec / sec
                        window.addLast(now to netRec)
                        while (window.size > 2 && now - window.first().first > 1_200_000_000L) window.removeFirst()
                        val oldest = window.first()
                        val wDt = (now - oldest.first) / 1_000_000_000.0
                        val wBps = if (wDt >= 0.4) (netRec - oldest.second).coerceAtLeast(0L) / wDt else avg
                        if (sec >= 1.5 && wDt >= 0.8) peakBps = maxOf(peakBps, wBps)
                        val pct = if (totalBytes > 0L) ((rec * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
                        _transfer.update {
                            it.copy(
                                sessionId = sid,
                                status = CipherBeamTransferStatus.TRANSFERRING,
                                peerName = senderName,
                                isSending = false,
                                bytesTransferred = rec,
                                totalBytes = totalBytes,
                                averageBytesPerSecond = avg,
                                peakBytesPerSecond = peakBps,
                                verificationCode = cipher.verificationCode,
                                cipherSuite = suiteLabel,
                                message = "Receiving over Wi-Fi Direct ($mLanes lanes)"
                            )
                        }
                        TransferForegroundService.startOrUpdate(
                            ctx, "Receiving ($pct%)", "%.1f MB/s avg · $senderName".format(avg / 1_048_576.0), pct
                        )
                    }
                }
            } else null

            var savedPath: String? = null
            try {
                files.forEachIndexed { idx, f ->
                    val (hType, hJson) = TransferProtocol.readEncryptedJson(input, cipher)
                    if (hType != TransferProtocol.FrameType.FILE_HEADER) throw IOException("Expected file header")
                    val fName = hJson.optString("name", f.name)
                    val fSize = hJson.optLong("size", f.sizeBytes)
                    val fIndex = hJson.optInt("fileIndex", idx)
                    val fLanes = hJson.optInt("lanes", 1)
                    val fChunk = hJson.optInt("chunkSize", CHUNK_SIZE)
                    val fResume = hJson.optLong("resumeOffset", 0L).coerceIn(0L, fSize)

                    val finalFile = if (!isLoopback) File(receiveDir, ResumeCheckpoint.sanitizeName(fName)) else null
                    checkpoint = if (!isLoopback && fLanes > 1 && fSize > 0L) {
                        ResumeCheckpoint.loadIfMatching(receiveDir, fName, fSize, fChunk)
                            ?: ResumeCheckpoint.createFresh(receiveDir, fName, fSize, fChunk)
                    } else null
                    tempFile = checkpoint?.partFile ?: finalFile?.let { File(receiveDir, ".${it.name}.part") }
                    if (fResume > 0L) {
                        activeSession.totalBytesTransferred.addAndGet(fResume)
                        totalResumeSkipped.addAndGet(fResume)
                    }

                    if (!isLoopback) {
                        _transfer.update {
                            it.copy(
                                fileName = fName,
                                fileIndex = idx + 1,
                                totalFiles = files.size
                            )
                        }
                    }

                    if (fLanes > 1) {
                        var raf: RandomAccessFile? = null
                        var ch: FileChannel? = null
                        var ok = false
                        val slot = activeSession.slotFor(fIndex)
                        try {
                            if (tempFile != null) {
                                raf = RandomAccessFile(tempFile, "rw")
                                if (fSize > 0L && raf.length() < fSize) try { raf.setLength(fSize) } catch (_: Exception) {}
                                ch = raf.channel
                            }
                            slot.prepare(ch, checkpoint)
                            val (cType, _) = TransferProtocol.readEncryptedJson(input, cipher)
                            if (cType != TransferProtocol.FrameType.FILE_COMPLETE) throw IOException("Missing FILE_COMPLETE")
                            slot.laneFinished.values.forEach { it.await() }
                            ch?.force(false)
                            ok = true
                            checkpoint?.delete()
                        } finally {
                            if (!ok) checkpoint?.save()
                            activeSession.removeSlot(fIndex)
                            try { ch?.close() } catch (_: Exception) {}
                            try { raf?.close() } catch (_: Exception) {}
                        }
                    } else {
                        val fOut = tempFile?.let { BufferedOutputStream(FileOutputStream(it), 2 * 1024 * 1024) }
                        val maxP = 2 * 1024 * 1024
                        val wBuf = ByteArray(maxP + TransferProtocol.GCM_TAG_BYTES)
                        val pBuf = ByteArray(maxP)
                        try {
                            while (true) {
                                val (ft, pLen) = TransferProtocol.readEncryptedFrameFast(input, cipher, wBuf, pBuf)
                                if (ft == TransferProtocol.FrameType.FILE_CHUNK) {
                                    fOut?.write(pBuf, 0, pLen)
                                    activeSession.totalBytesTransferred.addAndGet(pLen.toLong())
                                } else if (ft == TransferProtocol.FrameType.FILE_COMPLETE) break
                            }
                            fOut?.flush()
                        } finally { fOut?.close() }
                    }

                    if (finalFile != null && tempFile != null) {
                        tempFile.renameTo(finalFile)
                        savedPath = finalFile.absolutePath
                        tempFile = null
                    }
                }
            } finally {
                telemetryRunning = false
                telemetryJob?.cancel()
            }

            TransferProtocol.writeEncryptedJson(output, cipher, TransferProtocol.FrameType.BATCH_COMPLETE, JSONObject().put("verified", true))
            if (!isLoopback) {
                val rec = activeSession.totalBytesTransferred.get()
                val netRec = (rec - totalResumeSkipped.get()).coerceAtLeast(0L)
                val sec = ((System.nanoTime() - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
                val avg = netRec / sec
                _transfer.update {
                    it.copy(
                        status = CipherBeamTransferStatus.COMPLETED,
                        bytesTransferred = rec,
                        averageBytesPerSecond = avg,
                        peakBytesPerSecond = maxOf(peakBps, avg),
                        savedFilePath = savedPath,
                        message = "Saved ${files.size} file(s) to Downloads/CipherBeam"
                    )
                }
                _lastNotice.value = "Received ${files.size} file(s) into Downloads/CipherBeam (%.2f MB/s avg)".format(avg / 1_048_576.0)
            }
        } catch (e: Exception) {
            if (checkpoint == null) tempFile?.delete()
            activeSession?.failAllLanes(e)
            if (!isLoopback) {
                _transfer.update { it.copy(status = CipherBeamTransferStatus.FAILED, message = e.message ?: "Receive failed") }
            }
        } finally {
            activeSession?.let { activeReceiveSessions.remove(it.sessionId) }
            try { socket.close() } catch (_: Exception) {}
            releaseLocks()
            TransferForegroundService.stop(ctx)
        }
    }
}
