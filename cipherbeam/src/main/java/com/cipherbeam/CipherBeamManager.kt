package com.cipherbeam

import android.Manifest
import android.content.Context
import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pDevice
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

private class ActiveReceiveSession(
    val sessionId: String,
    val laneAuthToken: String,
    val parentCipher: SessionCipher,
    val expectedLanes: Int,
    val totalBytesTransferred: AtomicLong = AtomicLong(0L),
    @Volatile var currentFileChannel: FileChannel? = null,
    @Volatile var currentCheckpoint: ResumeCheckpoint? = null,
    val checkpointCounter: AtomicLong = AtomicLong(0L),
    @Volatile var fileReadySignal: CompletableDeferred<Boolean> = CompletableDeferred(),
    val laneFinishedSignal: ConcurrentHashMap<Int, CompletableDeferred<Boolean>> = ConcurrentHashMap()
) {
    private val laneSockets = ConcurrentHashMap<Int, Socket>()

    fun registerLaneSocket(idx: Int, socket: Socket) { laneSockets[idx] = socket }
    fun unregisterLaneSocket(idx: Int) { laneSockets.remove(idx) }

    fun prepareFile(channel: FileChannel?, checkpoint: ResumeCheckpoint?) {
        currentFileChannel = channel
        currentCheckpoint = checkpoint
        checkpointCounter.set(0L)
        laneFinishedSignal.clear()
        for (i in 0 until expectedLanes) laneFinishedSignal[i] = CompletableDeferred()
        fileReadySignal.complete(true)
    }

    fun recordChunkSaved(offset: Long, len: Int) {
        val cp = currentCheckpoint ?: return
        cp.markChunkCompleted(offset, len)
        if (checkpointCounter.incrementAndGet() % 16L == 0L) cp.save()
    }

    fun resetFileReady() { fileReadySignal = CompletableDeferred() }
    fun completeLane(idx: Int) { laneFinishedSignal[idx]?.complete(true) }

    fun failAllLanes(error: Throwable) {
        laneFinishedSignal.values.forEach { it.completeExceptionally(error) }
        laneSockets.values.forEach { try { it.close() } catch (_: Exception) {} }
        laneSockets.clear()
    }
}

/**
 * Wi-Fi Direct ONLY CipherBeam v2.2 engine singleton for AS File Explorer.
 *
 * - ZERO local Wi-Fi / router / mDNS / LAN broadcast dependency.
 * - Direct device-to-device Wi-Fi P2P (WifiP2pManager, typically 192.168.49.1).
 * - Native C++17 X25519 + ChaCha20-Poly1305 AEAD (16KB page-aligned libcipherbeam_native.so).
 * - 4x parallel TCP turbo lanes (1 MB chunks, 4 MB socket buffers, soTimeout=0 on control).
 * - BitSet crash-safe resume-from-offset (.part + .cbmmeta).
 * - Monotonic System.nanoTime() true AVERAGE SPEED + 1.0s sliding-window PEAK SPEED.
 * - dataSync Foreground Service + WifiLock (LOW_LATENCY) + PARTIAL_WAKE_LOCK.
 */
object CipherBeamManager {
    private const val TAG = "CipherBeamManager"
    private const val PREFS_NAME = "cipherbeam_module_prefs"
    private const val KEY_ENABLED = "p2p_enabled"
    private const val CHUNK_SIZE = 1024 * 1024      // 1 MB chunks
    private const val SOCKET_BUFFER = 4 * 1024 * 1024 // 4 MB TCP buffers
    private const val PARALLEL_LANES = 4

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val secureRandom = SecureRandom()
    private val cancelRequested = AtomicBoolean(false)
    private val activeDataSockets = ConcurrentHashMap<Int, Socket>()
    private val activeReceiveSessions = ConcurrentHashMap<String, ActiveReceiveSession>()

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

    private val _transfer = MutableStateFlow(CipherBeamTransferState())
    val transfer: StateFlow<CipherBeamTransferState> = _transfer.asStateFlow()

    private val _incomingRequest = MutableStateFlow<CipherBeamIncomingRequest?>(null)
    val incomingRequest: StateFlow<CipherBeamIncomingRequest?> = _incomingRequest.asStateFlow()

    private val _p2pPeers = MutableStateFlow<List<WifiP2pDevice>>(emptyList())
    val p2pPeers: StateFlow<List<WifiP2pDevice>> = _p2pPeers.asStateFlow()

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

        val mgr = WifiDirectManager(
            context = ctx,
            onGroupConnected = { goIp, isGo ->
                val p2pIp = mgrIpFallback(goIp)
                _localP2pIp.value = p2pIp
                startServer()
                _lastNotice.value = if (isGo) {
                    "Wi-Fi Direct Host ready at $goIp"
                } else {
                    "Wi-Fi Direct linked to $goIp"
                }
            },
            onGroupDisconnected = {
                _localP2pIp.value = "192.168.49.1"
                _lastNotice.value = "Wi-Fi Direct group closed."
            }
        )
        wifiDirect = mgr
        scope.launch { mgr.p2pPeers.collect { _p2pPeers.value = it } }
        scope.launch { mgr.isGroupFormed.collect { _isGroupFormed.value = it } }
        scope.launch { mgr.isGroupOwner.collect { _isGroupOwner.value = it } }
        scope.launch { mgr.connectedHostIp.collect { _connectedHostIp.value = it } }
        scope.launch { mgr.statusText.collect { _p2pStatus.value = it } }
        scope.launch { mgr.thisDeviceName.collect { _thisDeviceName.value = it; deviceName = it } }
        scope.launch { mgr.thisDeviceAddress.collect { _thisDeviceAddress.value = it } }
        scope.launch { mgr.connectedDevices.collect { _connectedDevices.value = it } }
        scope.launch { mgr.groupNetworkName.collect { _groupNetworkName.value = it } }

        mgr.start()
        if (savedEnabled) {
            startServer()
        }
    }

    private fun mgrIpFallback(goIp: String): String =
        wifiDirect?.getP2pLocalIpv4() ?: goIp

    fun hasP2pPermission(): Boolean = wifiDirect?.hasRequiredPermissions() ?: false
    fun isLocationServiceEnabled(): Boolean = wifiDirect?.isLocationServiceEnabled() ?: true
    fun isWifiRadioEnabled(): Boolean = wifiDirect?.isWifiRadioEnabled() ?: true
    fun refreshP2pState() { wifiDirect?.refreshDeviceState() }

    fun setEnabled(context: Context, on: Boolean) {
        init(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, on).apply()
        _enabled.value = on
        if (on) {
            startServer()
            wifiDirect?.discoverPeers()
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

    fun scanP2p() {
        val ctx = appContext ?: return
        if (!_enabled.value) setEnabled(ctx, true)
        wifiDirect?.discoverPeers()
    }

    fun connectP2pDevice(device: WifiP2pDevice) {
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
        hostIp = _connectedHostIp.value ?: "",
        port = TransferProtocol.DEFAULT_PORT
    )

    fun sendFile(file: File, targetHost: String? = null) {
        val host = targetHost?.trim()?.takeIf { it.isNotBlank() } ?: _connectedHostIp.value
        if (host.isNullOrBlank()) {
            _lastNotice.value = "Connect to a Wi-Fi Direct peer first."
            return
        }
        if (!file.exists() || !file.isFile) {
            _lastNotice.value = "File not found: ${file.name}"
            return
        }
        if (_transfer.value.isActive) return
        cancelRequested.set(false)
        activeJob = scope.launch {
            performSend(CipherBeamPeer("$host:${TransferProtocol.DEFAULT_PORT}", host, host), file)
        }
    }

    fun testDirectLoopback(payloadMb: Int = 32) {
        if (_transfer.value.isActive) return
        startServer()
        cancelRequested.set(false)
        activeJob = scope.launch {
            delay(150L)
            performSend(
                peer = CipherBeamPeer("loopback", "Direct Self-Test", "127.0.0.1", TransferProtocol.DEFAULT_PORT),
                file = null,
                syntheticBytes = payloadMb * 1024L * 1024L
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

    private suspend fun performSend(peer: CipherBeamPeer, file: File?, syntheticBytes: Long = 0L) {
        val ctx = appContext ?: return
        acquireLocks()
        val sessionId = UUID.randomUUID().toString().take(8)
        val fileName = file?.name ?: "cipherbeam_p2p_test_${syntheticBytes / (1024 * 1024)}MB.bin"
        val fileSize = file?.length() ?: syntheticBytes
        val isLoopback = file == null
        val totalSent = AtomicLong(0L)
        var peakBps = 0.0
        var socket: Socket? = null

        _transfer.value = CipherBeamTransferState(
            sessionId = sessionId,
            status = CipherBeamTransferStatus.CONNECTING,
            fileName = fileName,
            peerName = peer.name,
            isSending = true,
            totalBytes = fileSize,
            message = "Connecting over Wi-Fi Direct…"
        )
        TransferForegroundService.startOrUpdate(ctx, "Sending $fileName", "Connecting over Wi-Fi Direct…", -1)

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
            val lanes = if (fileSize >= 4L * 1024 * 1024) minOf(PARALLEL_LANES, serverLanes).coerceIn(1, 8) else 1
            val suiteLabel = "${if (cipher.suite == CryptoSuite.X25519_CHACHA20_POLY1305) "X25519·ChaCha20" else "AES-256-GCM"} · ${lanes}x P2P"

            val manifest = TransferProtocol.buildManifestJson(
                sessionId, deviceName, listOf(CipherBeamFileMeta("f0", fileName, fileSize)), lanes
            )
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
            val resumeOffset = if (!isLoopback) {
                (resumeOffsets?.optLong(ResumeCheckpoint.keyFor(fileName, fileSize), 0L) ?: 0L).coerceIn(0L, fileSize)
            } else 0L
            if (resumeOffset > 0L) totalSent.addAndGet(resumeOffset)

            val headerJson = JSONObject()
                .put("id", "f0")
                .put("name", fileName)
                .put("size", fileSize)
                .put("chunkSize", CHUNK_SIZE)
                .put("resumeOffset", resumeOffset)
                .put("lanes", lanes)
            TransferProtocol.writeEncryptedJson(output, cipher, TransferProtocol.FrameType.FILE_HEADER, headerJson)

            val startNanos = System.nanoTime()
            var telemetryRunning = true
            val telemetryJob = scope.launch {
                val window = ArrayDeque<Pair<Long, Long>>().apply { addLast(startNanos to resumeOffset) }
                while (telemetryRunning && !cancelRequested.get()) {
                    delay(200L)
                    val nowNanos = System.nanoTime()
                    val sent = totalSent.get()
                    val elapsedSec = ((nowNanos - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
                    val avgBps = (sent - resumeOffset).coerceAtLeast(0L) / elapsedSec
                    window.addLast(nowNanos to sent)
                    while (window.size > 2 && (nowNanos - window.first().first) > 1_200_000_000L) window.removeFirst()
                    val oldest = window.first()
                    val wDt = (nowNanos - oldest.first) / 1_000_000_000.0
                    val wBps = if (wDt >= 0.4) (sent - oldest.second).coerceAtLeast(0L) / wDt else avgBps
                    if (elapsedSec >= 1.5 && wDt >= 0.8) peakBps = maxOf(peakBps, wBps)
                    val eta = if (avgBps > 1.0) ((fileSize - sent).coerceAtLeast(0L) / avgBps).toLong() else null
                    val pct = if (fileSize > 0L) ((sent * 100L) / fileSize).toInt().coerceIn(0, 100) else 0
                    _transfer.update {
                        it.copy(
                            status = CipherBeamTransferStatus.TRANSFERRING,
                            bytesTransferred = sent,
                            averageBytesPerSecond = avgBps,
                            peakBytesPerSecond = peakBps,
                            etaSeconds = eta,
                            message = if (resumeOffset > 0L) "Resumed from ${resumeOffset / (1024 * 1024)} MB" else "Streaming over Wi-Fi Direct ($lanes lanes)"
                        )
                    }
                    TransferForegroundService.startOrUpdate(
                        ctx, "Sending $fileName ($pct%)", "%.1f MB/s avg · $serverName".format(avgBps / 1_048_576.0), pct
                    )
                }
            }

            try {
                if (lanes > 1) {
                    val token = cipher.deriveLaneAuthTokenHex()
                    sendMultiLane(peer, sessionId, token, cipher, file, fileSize, lanes, resumeOffset, totalSent)
                } else {
                    sendSingleLane(output, cipher, file, fileSize, totalSent)
                }
            } finally {
                telemetryRunning = false
                telemetryJob.cancel()
            }

            TransferProtocol.writeEncryptedJson(
                output, cipher, TransferProtocol.FrameType.FILE_COMPLETE,
                JSONObject().put("gcmVerified", true).put("bytes", fileSize)
            )
            val (doneType, _) = TransferProtocol.readEncryptedJson(input, cipher)
            if (doneType != TransferProtocol.FrameType.BATCH_COMPLETE) throw IOException("Verification incomplete")

            val finalSec = ((System.nanoTime() - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
            val finalAvg = (totalSent.get() - resumeOffset).coerceAtLeast(0L) / finalSec
            _transfer.update {
                it.copy(
                    status = CipherBeamTransferStatus.COMPLETED,
                    bytesTransferred = fileSize,
                    averageBytesPerSecond = finalAvg,
                    peakBytesPerSecond = maxOf(peakBps, finalAvg),
                    etaSeconds = 0L,
                    message = "Complete · %.2f MB/s avg".format(finalAvg / 1_048_576.0)
                )
            }
            _lastNotice.value = "Sent $fileName (%.2f MB/s avg)".format(finalAvg / 1_048_576.0)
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
        peer: CipherBeamPeer,
        sessionId: String,
        authToken: String,
        parentCipher: SessionCipher,
        file: File?,
        totalSize: Long,
        lanes: Int,
        startOffset: Long,
        totalSent: AtomicLong
    ) = coroutineScope {
        val nextOffset = AtomicLong(startOffset)
        val syntheticPattern = if (file == null) ByteArray(CHUNK_SIZE).also { secureRandom.nextBytes(it) } else null
        val fis = file?.let { FileInputStream(it) }
        val channel = fis?.channel
        try {
            val jobs = (0 until lanes).map { laneIdx ->
                async(Dispatchers.IO) {
                    val ls = Socket()
                    activeDataSockets[laneIdx] = ls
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
                            JSONObject().put("sessionId", sessionId).put("laneIndex", laneIdx).put("authToken", authToken)
                        )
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
                            }
                            TransferProtocol.writeEncryptedFrameFast(
                                out, laneCipher, TransferProtocol.FrameType.FILE_CHUNK_STRIPED,
                                plainBuf, 0, TransferProtocol.STRIPE_OFFSET_BYTES + toSend, wireBuf
                            )
                            totalSent.addAndGet(toSend.toLong())
                        }
                        out.flush()
                        TransferProtocol.writeEncryptedJson(out, laneCipher, TransferProtocol.FrameType.LANE_COMPLETE, JSONObject())
                    } finally {
                        activeDataSockets.remove(laneIdx)
                        try { ls.close() } catch (_: Exception) {}
                    }
                }
            }
            jobs.awaitAll()
        } finally {
            try { channel?.close() } catch (_: Exception) {}
            try { fis?.close() } catch (_: Exception) {}
        }
    }

    private fun sendSingleLane(
        output: DataOutputStream,
        cipher: SessionCipher,
        file: File?,
        totalSize: Long,
        totalSent: AtomicLong
    ) {
        val plainBuf = ByteArray(CHUNK_SIZE)
        val wireBuf = ByteArray(TransferProtocol.FRAME_HEADER_BYTES + CHUNK_SIZE + TransferProtocol.GCM_TAG_BYTES)
        if (file == null) {
            secureRandom.nextBytes(plainBuf)
            var rem = totalSize
            while (rem > 0L) {
                val n = minOf(CHUNK_SIZE.toLong(), rem).toInt()
                TransferProtocol.writeEncryptedFrameFast(output, cipher, TransferProtocol.FrameType.FILE_CHUNK, plainBuf, 0, n, wireBuf)
                rem -= n
                totalSent.addAndGet(n.toLong())
            }
        } else {
            FileInputStream(file).use { s ->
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
        val laneIdx = json.optInt("laneIndex", -1)
        val token = json.optString("authToken", "")
        val session = activeReceiveSessions[sessionId] ?: throw SecurityException("Unknown session")
        if (token.isEmpty() || token != session.laneAuthToken) throw SecurityException("Bad token")
        tuneSocket(socket, isControl = false)
        session.registerLaneSocket(laneIdx, socket)
        session.fileReadySignal.await()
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
                    val ch = session.currentFileChannel
                    if (ch != null && len > 0) {
                        var w = 0
                        while (w < len) {
                            writeBuf.clear()
                            writeBuf.position(TransferProtocol.STRIPE_OFFSET_BYTES + w)
                            writeBuf.limit(TransferProtocol.STRIPE_OFFSET_BYTES + len)
                            w += ch.write(writeBuf, offset + w)
                        }
                        session.recordChunkSaved(offset, len)
                    }
                    session.totalBytesTransferred.addAndGet(len.toLong())
                } else if (ft == TransferProtocol.FrameType.LANE_COMPLETE) {
                    session.completeLane(laneIdx)
                    break
                } else {
                    throw IOException("Unexpected lane frame: $ft")
                }
            }
        } catch (e: Exception) {
            session.failAllLanes(e)
            throw e
        } finally {
            session.unregisterLaneSocket(laneIdx)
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
        val isLoopback = hello.optBoolean("loopback", false) && (socket.inetAddress?.hostAddress == "127.0.0.1")
        try {
            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream(), 256 * 1024))
            val senderName = hello.optString("deviceName", socket.inetAddress?.hostAddress ?: "Peer")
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

            val accepted = if (isLoopback) true else {
                val def = CompletableDeferred<Boolean>()
                pendingApproval = def
                _incomingRequest.value = CipherBeamIncomingRequest(
                    sid, senderName, socket.inetAddress?.hostAddress ?: "p2p", files, totalBytes, cipher.verificationCode, suiteLabel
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
                        if (rec > lastBytes) { lastBytes = rec; lastNanos = now }
                        else if (now - lastNanos > 45_000_000_000L) {
                            activeSession.failAllLanes(IOException("Transfer stalled for 45s"))
                            break
                        }
                        val sec = ((now - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
                        val avg = rec / sec
                        window.addLast(now to rec)
                        while (window.size > 2 && now - window.first().first > 1_200_000_000L) window.removeFirst()
                        val oldest = window.first()
                        val wDt = (now - oldest.first) / 1_000_000_000.0
                        val wBps = if (wDt >= 0.4) (rec - oldest.second).coerceAtLeast(0L) / wDt else avg
                        if (sec >= 1.5 && wDt >= 0.8) peakBps = maxOf(peakBps, wBps)
                        val pct = if (totalBytes > 0L) ((rec * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
                        _transfer.value = CipherBeamTransferState(
                            sessionId = sid,
                            status = CipherBeamTransferStatus.TRANSFERRING,
                            fileName = files.firstOrNull()?.name ?: "",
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
                        TransferForegroundService.startOrUpdate(ctx, "Receiving ($pct%)", "%.1f MB/s avg · $senderName".format(avg / 1_048_576.0), pct)
                    }
                }
            } else null

            var savedPath: String? = null
            try {
                for (f in files) {
                    val (hType, hJson) = TransferProtocol.readEncryptedJson(input, cipher)
                    if (hType != TransferProtocol.FrameType.FILE_HEADER) throw IOException("Expected file header")
                    val fName = hJson.optString("name", f.name)
                    val fSize = hJson.optLong("size", f.sizeBytes)
                    val fLanes = hJson.optInt("lanes", 1)
                    val fChunk = hJson.optInt("chunkSize", CHUNK_SIZE)
                    val fResume = hJson.optLong("resumeOffset", 0L).coerceIn(0L, fSize)

                    val finalFile = if (!isLoopback) File(receiveDir, ResumeCheckpoint.sanitizeName(fName)) else null
                    checkpoint = if (!isLoopback && fLanes > 1 && fSize > 0L) {
                        ResumeCheckpoint.loadIfMatching(receiveDir, fName, fSize, fChunk)
                            ?: ResumeCheckpoint.createFresh(receiveDir, fName, fSize, fChunk)
                    } else null
                    tempFile = checkpoint?.partFile ?: finalFile?.let { File(receiveDir, ".${it.name}.part") }
                    if (fResume > 0L) activeSession.totalBytesTransferred.addAndGet(fResume)

                    if (fLanes > 1) {
                        var raf: RandomAccessFile? = null
                        var ch: FileChannel? = null
                        var ok = false
                        try {
                            if (tempFile != null) {
                                raf = RandomAccessFile(tempFile, "rw")
                                if (fSize > 0L && raf.length() < fSize) try { raf.setLength(fSize) } catch (_: Exception) {}
                                ch = raf.channel
                            }
                            activeSession.prepareFile(ch, checkpoint)
                            val (cType, _) = TransferProtocol.readEncryptedJson(input, cipher)
                            if (cType != TransferProtocol.FrameType.FILE_COMPLETE) throw IOException("Missing FILE_COMPLETE")
                            activeSession.laneFinishedSignal.values.forEach { it.await() }
                            ch?.force(false)
                            ok = true
                            checkpoint?.delete()
                        } finally {
                            if (!ok) checkpoint?.save()
                            activeSession.currentFileChannel = null
                            activeSession.currentCheckpoint = null
                            activeSession.resetFileReady()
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
                val sec = ((System.nanoTime() - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
                val avg = rec / sec
                _transfer.update {
                    it.copy(
                        status = CipherBeamTransferStatus.COMPLETED,
                        bytesTransferred = rec,
                        averageBytesPerSecond = avg,
                        peakBytesPerSecond = maxOf(peakBps, avg),
                        savedFilePath = savedPath,
                        message = "Saved to Downloads/CipherBeam"
                    )
                }
                _lastNotice.value = "Received into Downloads/CipherBeam (%.2f MB/s avg)".format(avg / 1_048_576.0)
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
