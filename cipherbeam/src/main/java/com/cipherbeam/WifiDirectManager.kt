package com.cipherbeam

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Pure Wi-Fi Direct (WifiP2pManager) discovery, group credential sharing,
 * current-device status, and direct QR pairing manager.
 *
 * Key Android 10+ (API 29+) improvements:
 * - Captures real `group.networkName` (DIRECT-xx-...) and `group.passphrase` for QR pairing.
 * - Joins directly via `WifiP2pConfig.Builder().setNetworkName().setPassphrase()` — bypasses
 *   Android MAC masking (`02:00:00:00:00:00`) and WPS discovery timeouts completely.
 * - Handles `BUSY` / stale group cleanup cleanly when switching from Host to Scan/QR Join.
 */
class WifiDirectManager(
    private val context: Context,
    private val onGroupConnected: (groupOwnerIp: String, isGroupOwner: Boolean) -> Unit,
    private val onGroupDisconnected: () -> Unit = {}
) {
    private val manager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val locationManager: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var channel: WifiP2pManager.Channel? = null
    private var receiverRegistered = false
    private var groupInfoRetries = 0
    private var scanRetries = 0
    @Volatile private var pendingQrTargetName: String? = null
    @Volatile private var pendingQrPayload: QrP2pPayload? = null

    private val _p2pEnabled = MutableStateFlow(false)
    val p2pEnabled: StateFlow<Boolean> = _p2pEnabled.asStateFlow()

    private val _thisDeviceName = MutableStateFlow(Build.MODEL ?: "Android")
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

    private val _p2pPeers = MutableStateFlow<List<WifiP2pDevice>>(emptyList())
    val p2pPeers: StateFlow<List<WifiP2pDevice>> = _p2pPeers.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _connectedHostIp = MutableStateFlow<String?>(null)
    val connectedHostIp: StateFlow<String?> = _connectedHostIp.asStateFlow()

    private val _isGroupOwner = MutableStateFlow(false)
    val isGroupOwner: StateFlow<Boolean> = _isGroupOwner.asStateFlow()

    private val _isGroupFormed = MutableStateFlow(false)
    val isGroupFormed: StateFlow<Boolean> = _isGroupFormed.asStateFlow()

    private val _statusText = MutableStateFlow("Grant Location + Wi-Fi Direct to connect")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val peerListListener = WifiP2pManager.PeerListListener { peerList ->
        val list = peerList.deviceList.sortedBy { it.deviceName.lowercase() }
        _p2pPeers.value = list

        val targetName = pendingQrTargetName
        if (!targetName.isNullOrBlank() && !_isGroupFormed.value) {
            val match = list.firstOrNull {
                it.deviceName.equals(targetName, ignoreCase = true) ||
                    it.deviceName.contains(targetName, ignoreCase = true) ||
                    targetName.contains(it.deviceName, ignoreCase = true)
            }
            if (match != null) {
                pendingQrTargetName = null
                connectToDevice(match.deviceAddress, match.deviceName.ifBlank { targetName })
                return@PeerListListener
            }
        }

        if (!_isGroupFormed.value) {
            _statusText.value = if (list.isEmpty()) {
                "No nearby Wi-Fi Direct devices yet. Open CipherBeam on the other phone & tap Scan."
            } else {
                "Found ${list.size} Wi-Fi Direct device(s). Tap Connect."
            }
        }
    }

    private val groupInfoListener = WifiP2pManager.GroupInfoListener { group: WifiP2pGroup? ->
        if (group != null) {
            _groupNetworkName.value = group.networkName
            _groupPassphrase.value = group.passphrase?.takeIf { it.isNotBlank() }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && group.frequency > 0) {
                _groupFrequencyMhz.value = group.frequency
            }
            val names = mutableListOf<String>()
            if (group.isGroupOwner) {
                group.clientList?.forEach { client ->
                    names.add(client.deviceName.ifBlank { client.deviceAddress })
                }
            } else {
                group.owner?.let { owner ->
                    names.add("${owner.deviceName.ifBlank { "Group Owner" }} (Host)")
                }
            }
            _connectedDevices.value = names

            // Retry briefly if Android has not populated the passphrase yet
            if (group.isGroupOwner && group.passphrase.isNullOrBlank() && groupInfoRetries < 5) {
                groupInfoRetries++
                mainHandler.postDelayed({ requestGroupInfo() }, 700L)
            } else {
                groupInfoRetries = 0
            }
        } else {
            _groupNetworkName.value = null
            _groupPassphrase.value = null
            _groupFrequencyMhz.value = null
            _connectedDevices.value = emptyList()
        }
    }

    private val connectionInfoListener = WifiP2pManager.ConnectionInfoListener { info: WifiP2pInfo? ->
        if (info != null && info.groupFormed) {
            val goIp = info.groupOwnerAddress?.hostAddress
            _isGroupFormed.value = true
            _isGroupOwner.value = info.isGroupOwner
            _connectedHostIp.value = goIp
            _isScanning.value = false
            pendingQrPayload = null
            pendingQrTargetName = null
            _statusText.value = if (info.isGroupOwner) {
                "Hosting Wi-Fi Direct group (${goIp ?: "192.168.49.1"})"
            } else {
                "Wi-Fi Direct connected to ${goIp ?: "192.168.49.1"}"
            }
            groupInfoRetries = 0
            requestGroupInfo()
            if (!goIp.isNullOrBlank()) {
                onGroupConnected(goIp, info.isGroupOwner)
            }
        } else {
            val wasFormed = _isGroupFormed.value
            _isGroupFormed.value = false
            _isGroupOwner.value = false
            _connectedHostIp.value = null
            _connectedDevices.value = emptyList()
            _groupNetworkName.value = null
            _groupPassphrase.value = null
            _groupFrequencyMhz.value = null
            if (wasFormed) {
                _statusText.value = "Wi-Fi Direct disconnected."
                onGroupDisconnected()
            }
        }
    }

    private val p2pReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                    _p2pEnabled.value = state == WifiP2pManager.WIFI_P2P_STATE_ENABLED
                    if (!_p2pEnabled.value) {
                        _isScanning.value = false
                        _statusText.value = "Turn ON Wi-Fi switch to use Wi-Fi Direct (no router needed)."
                    }
                }
                WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(WifiP2pManager.EXTRA_DISCOVERY_STATE, -1)
                    _isScanning.value = state == WifiP2pManager.WIFI_P2P_DISCOVERY_STARTED
                }
                WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE, WifiP2pDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE)
                    }
                    updateThisDevice(device)
                }
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestPeers()
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    channel?.let {
                        manager?.requestConnectionInfo(it, connectionInfoListener)
                        requestGroupInfo()
                    }
                }
            }
        }
    }

    private fun updateThisDevice(device: WifiP2pDevice?) {
        if (device == null) return
        if (!device.deviceName.isNullOrBlank()) {
            _thisDeviceName.value = device.deviceName
        }
        if (!device.deviceAddress.isNullOrBlank()) {
            _thisDeviceAddress.value = device.deviceAddress
        }
    }

    fun start() {
        val mgr = manager ?: run {
            _statusText.value = "Wi-Fi Direct not supported on this device."
            return
        }
        if (channel == null) {
            channel = mgr.initialize(context, Looper.getMainLooper(), null)
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(p2pReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(p2pReceiver, filter)
            }
            receiverRegistered = true
        }
        refreshDeviceState()
    }

    @SuppressLint("MissingPermission")
    fun refreshDeviceState() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (hasRequiredPermissions()) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    mgr.requestDeviceInfo(ch) { dev -> updateThisDevice(dev) }
                }
                mgr.requestConnectionInfo(ch, connectionInfoListener)
                requestGroupInfo()
                requestPeers()
            } catch (_: SecurityException) {
            }
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                android.Manifest.permission.NEARBY_WIFI_DEVICES,
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
        } else {
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    fun hasLocationPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        android.Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    fun hasRequiredPermissions(): Boolean {
        val locOk = hasLocationPermission()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val nearbyOk = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
            locOk && nearbyOk
        } else {
            locOk
        }
    }

    fun isLocationServiceEnabled(): Boolean {
        val lm = locationManager ?: return true
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lm.isLocationEnabled
            } else {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        } catch (_: Exception) {
            true
        }
    }

    fun isWifiRadioEnabled(): Boolean = try {
        wifiManager?.isWifiEnabled ?: _p2pEnabled.value
    } catch (_: Exception) {
        _p2pEnabled.value
    }

    fun getP2pLocalIpv4(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                if (!iface.name.startsWith("p2p")) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) return addr.hostAddress
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun discoverPeers(resetFirst: Boolean = false) {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!hasRequiredPermissions()) {
            _statusText.value = "Grant Location & Nearby Wi-Fi permissions first."
            return
        }
        if (!isLocationServiceEnabled()) {
            _statusText.value = "Turn ON Location (GPS) for Wi-Fi Direct discovery."
            return
        }
        if (!isWifiRadioEnabled()) {
            _statusText.value = "Turn ON Wi-Fi switch (no router needed)."
            return
        }
        refreshDeviceState()
        _isScanning.value = true
        _statusText.value = "Scanning Wi-Fi Direct devices…"

        val startScan = {
            try {
                mgr.discoverPeers(ch, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        scanRetries = 0
                        requestPeers()
                    }
                    override fun onFailure(reason: Int) {
                        if (reason == WifiP2pManager.BUSY && scanRetries < 2) {
                            scanRetries++
                            _statusText.value = "Wi-Fi Direct busy — retrying scan…"
                            mainHandler.postDelayed({ discoverPeers(resetFirst = false) }, 1200L)
                        } else {
                            _isScanning.value = false
                            _statusText.value = formatFailure("Scan failed", reason)
                            Log.w(TAG, "discoverPeers failed: $reason")
                        }
                    }
                })
            } catch (_: SecurityException) {
                _isScanning.value = false
                _statusText.value = "Location permission required for Wi-Fi Direct."
            }
        }

        if (resetFirst) {
            try {
                mgr.stopPeerDiscovery(ch, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() = startScan()
                    override fun onFailure(reason: Int) = startScan()
                })
            } catch (_: Exception) {
                startScan()
            }
        } else {
            startScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun createGroup() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!hasRequiredPermissions()) {
            _statusText.value = "Grant Location & Nearby Wi-Fi permissions first."
            return
        }
        if (!isLocationServiceEnabled()) {
            _statusText.value = "Turn ON Location (GPS) to host Wi-Fi Direct."
            return
        }
        if (!isWifiRadioEnabled()) {
            _statusText.value = "Turn ON Wi-Fi switch (no router needed)."
            return
        }
        if (_isGroupFormed.value && _isGroupOwner.value) {
            requestGroupInfo()
            return
        }
        _statusText.value = "Starting Wi-Fi Direct host group…"
        groupInfoRetries = 0
        try {
            mgr.createGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _statusText.value = "Wi-Fi Direct Host active. Ready for QR scan or Connect."
                    mgr.requestConnectionInfo(ch, connectionInfoListener)
                    requestGroupInfo()
                    // Delayed refreshes guarantee group SSID & passphrase arrive for QR generation
                    mainHandler.postDelayed({ requestGroupInfo() }, 700L)
                    mainHandler.postDelayed({ requestGroupInfo() }, 1800L)
                }
                override fun onFailure(reason: Int) {
                    if (reason == WifiP2pManager.BUSY) {
                        // Often means a group already exists or scan is active; inspect existing group first
                        mgr.requestConnectionInfo(ch, connectionInfoListener)
                        requestGroupInfo()
                    }
                    _statusText.value = formatFailure("Host failed", reason)
                    Log.w(TAG, "createGroup failed: $reason")
                }
            })
        } catch (_: SecurityException) {
            _statusText.value = "Location permission required to host Wi-Fi Direct."
        }
    }

    /**
     * Connects to a peer decoded from a CipherBeam QR code.
     * Priority order:
     * 1. Android 10+ direct SSID + passphrase join (`WifiP2pConfig.Builder`) — instant, no MAC masking!
     * 2. Direct MAC address join (when unmasked).
     * 3. Peer discovery + device name match fallback.
     */
    @SuppressLint("MissingPermission")
    fun connectByQrPayload(payload: QrP2pPayload) {
        if (!hasRequiredPermissions()) {
            _statusText.value = "Grant Location & Nearby Wi-Fi permissions to pair via QR."
            return
        }
        if (!isLocationServiceEnabled()) {
            _statusText.value = "Turn ON Location (GPS) to connect via QR."
            return
        }
        pendingQrPayload = payload
        val mgr = manager ?: return
        val ch = channel ?: return

        val performConnect = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && payload.hasGroupCredentials) {
                try {
                    val config = WifiP2pConfig.Builder()
                        .setNetworkName(payload.ssid)
                        .setPassphrase(payload.passphrase)
                        .enablePersistentMode(false)
                        .build()
                    _statusText.value = "Joining ${payload.deviceName} via Wi-Fi Direct QR…"
                    mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() {
                            _statusText.value = "Connecting directly to ${payload.deviceName}…"
                        }
                        override fun onFailure(reason: Int) {
                            Log.w(TAG, "QR SSID+pass connect failed ($reason), falling back")
                            fallbackQrConnect(payload)
                        }
                    })
                } catch (e: Exception) {
                    Log.w(TAG, "WifiP2pConfig.Builder exception, falling back", e)
                    fallbackQrConnect(payload)
                }
            } else {
                fallbackQrConnect(payload)
            }
        }

        // If this device is currently hosting its own group, leave it first so joining succeeds cleanly!
        if (_isGroupFormed.value) {
            _statusText.value = "Leaving previous group to join ${payload.deviceName}…"
            try {
                mgr.removeGroup(ch, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        _isGroupFormed.value = false
                        _isGroupOwner.value = false
                        _connectedHostIp.value = null
                        _connectedDevices.value = emptyList()
                        _groupNetworkName.value = null
                        _groupPassphrase.value = null
                        mainHandler.postDelayed({ performConnect() }, 450L)
                    }
                    override fun onFailure(reason: Int) {
                        mainHandler.postDelayed({ performConnect() }, 300L)
                    }
                })
            } catch (_: Exception) {
                performConnect()
            }
        } else {
            performConnect()
        }
    }

    private fun fallbackQrConnect(payload: QrP2pPayload) {
        if (payload.hasUsableMac) {
            connectToDevice(payload.macAddress, payload.deviceName)
        } else if (payload.deviceName.isNotBlank()) {
            pendingQrTargetName = payload.deviceName
            _statusText.value = "Searching Wi-Fi Direct for '${payload.deviceName}' from QR…"
            discoverPeers(resetFirst = true)
        } else {
            _statusText.value = "QR missing Wi-Fi Direct credentials. Ask receiver to tap Receive first."
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(deviceAddress: String, deviceName: String) {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!hasRequiredPermissions()) {
            _statusText.value = "Grant Location & Nearby Wi-Fi permissions first."
            return
        }
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
            wps.setup = WpsInfo.PBC
        }
        _statusText.value = "Connecting Wi-Fi Direct to $deviceName…"
        try {
            mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _statusText.value = "Invitation sent to $deviceName — tap Accept if prompted."
                }
                override fun onFailure(reason: Int) {
                    _statusText.value = formatFailure("Connect failed", reason)
                    Log.w(TAG, "connect failed: $reason")
                }
            })
        } catch (_: SecurityException) {
            _statusText.value = "Location permission required to connect Wi-Fi Direct."
        }
    }

    fun disconnectGroup() {
        val mgr = manager ?: return
        val ch = channel ?: return
        pendingQrTargetName = null
        pendingQrPayload = null
        try {
            mgr.removeGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _isGroupFormed.value = false
                    _isGroupOwner.value = false
                    _connectedHostIp.value = null
                    _connectedDevices.value = emptyList()
                    _groupNetworkName.value = null
                    _groupPassphrase.value = null
                    _groupFrequencyMhz.value = null
                    _statusText.value = "Wi-Fi Direct disconnected."
                    onGroupDisconnected()
                }
                override fun onFailure(reason: Int) {
                    Log.w(TAG, "removeGroup failed: $reason")
                }
            })
        } catch (_: Exception) {
        }
    }

    private fun formatFailure(prefix: String, reason: Int): String = when (reason) {
        WifiP2pManager.P2P_UNSUPPORTED -> "$prefix: Wi-Fi Direct unsupported on device."
        WifiP2pManager.BUSY -> "$prefix: Wi-Fi Direct busy — toggle Wi-Fi OFF/ON."
        else -> "$prefix (code $reason). Ensure Wi-Fi & Location are ON."
    }

    @SuppressLint("MissingPermission")
    private fun requestPeers() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!hasRequiredPermissions()) return
        try {
            mgr.requestPeers(ch, peerListListener)
        } catch (_: SecurityException) {
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestGroupInfo() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!hasRequiredPermissions()) return
        try {
            mgr.requestGroupInfo(ch, groupInfoListener)
        } catch (_: SecurityException) {
        }
    }

    fun shutdown() {
        mainHandler.removeCallbacksAndMessages(null)
        if (receiverRegistered) {
            try {
                context.unregisterReceiver(p2pReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
    }

    companion object {
        private const val TAG = "WifiDirectManager"
    }
}
