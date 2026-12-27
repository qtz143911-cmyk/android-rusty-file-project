package com.cipherbeam

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Pure Wi-Fi Direct (WifiP2pManager) discovery and pairing manager.
 * Zero local router / mDNS / LAN broadcast dependency.
 */
class WifiDirectManager(
    private val context: Context,
    private val onGroupConnected: (groupOwnerIp: String, isGroupOwner: Boolean) -> Unit,
    private val onGroupDisconnected: () -> Unit = {}
) {
    private val manager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var receiverRegistered = false

    private val _p2pEnabled = MutableStateFlow(false)
    val p2pEnabled: StateFlow<Boolean> = _p2pEnabled.asStateFlow()

    private val _p2pPeers = MutableStateFlow<List<WifiP2pDevice>>(emptyList())
    val p2pPeers: StateFlow<List<WifiP2pDevice>> = _p2pPeers.asStateFlow()

    private val _connectedHostIp = MutableStateFlow<String?>(null)
    val connectedHostIp: StateFlow<String?> = _connectedHostIp.asStateFlow()

    private val _isGroupOwner = MutableStateFlow(false)
    val isGroupOwner: StateFlow<Boolean> = _isGroupOwner.asStateFlow()

    private val _isGroupFormed = MutableStateFlow(false)
    val isGroupFormed: StateFlow<Boolean> = _isGroupFormed.asStateFlow()

    private val _statusText = MutableStateFlow("Wi-Fi Direct ready · Host Group or Scan P2P")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val peerListListener = WifiP2pManager.PeerListListener { peerList ->
        val list = peerList.deviceList.sortedBy { it.deviceName.lowercase() }
        _p2pPeers.value = list
        if (!_isGroupFormed.value) {
            _statusText.value = if (list.isEmpty()) {
                "Scanning Wi-Fi Direct… Open CipherBeam on the second device."
            } else {
                "Found ${list.size} Wi-Fi Direct device(s). Tap Connect."
            }
        }
    }

    private val connectionInfoListener = WifiP2pManager.ConnectionInfoListener { info: WifiP2pInfo? ->
        if (info != null && info.groupFormed) {
            val goIp = info.groupOwnerAddress?.hostAddress
            _isGroupFormed.value = true
            _isGroupOwner.value = info.isGroupOwner
            _connectedHostIp.value = goIp
            _statusText.value = if (info.isGroupOwner) {
                "Hosting Wi-Fi Direct group (${goIp ?: "192.168.49.1"})"
            } else {
                "Linked directly to ${goIp ?: "192.168.49.1"}"
            }
            if (!goIp.isNullOrBlank()) {
                onGroupConnected(goIp, info.isGroupOwner)
            }
        } else {
            val wasFormed = _isGroupFormed.value
            _isGroupFormed.value = false
            _isGroupOwner.value = false
            _connectedHostIp.value = null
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
                        _statusText.value = "Turn on Wi-Fi radio to use Wi-Fi Direct (no router needed)."
                    }
                }
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestPeers()
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    channel?.let { manager?.requestConnectionInfo(it, connectionInfoListener) }
                }
            }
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
        channel?.let { mgr.requestConnectionInfo(it, connectionInfoListener) }
    }

    fun hasRequiredPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }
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
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun discoverPeers() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!hasRequiredPermission()) {
            _statusText.value = "Grant Nearby Wi-Fi Devices permission to scan P2P."
            return
        }
        _statusText.value = "Scanning Wi-Fi Direct peers…"
        try {
            mgr.discoverPeers(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    requestPeers()
                }
                override fun onFailure(reason: Int) {
                    _statusText.value = "P2P scan failed (code $reason). Turn Wi-Fi radio ON."
                    Log.w(TAG, "discoverPeers failed: $reason")
                }
            })
        } catch (_: SecurityException) {
            _statusText.value = "Permission needed for Wi-Fi Direct discovery."
        }
    }

    @SuppressLint("MissingPermission")
    fun createGroup() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!hasRequiredPermission()) {
            _statusText.value = "Grant Nearby Wi-Fi Devices permission to host group."
            return
        }
        _statusText.value = "Creating Wi-Fi Direct host group…"
        try {
            mgr.createGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _statusText.value = "Wi-Fi Direct host ready. Other device can connect now."
                    mgr.requestConnectionInfo(ch, connectionInfoListener)
                }
                override fun onFailure(reason: Int) {
                    _statusText.value = "Could not create P2P group (code $reason)."
                    Log.w(TAG, "createGroup failed: $reason")
                }
            })
        } catch (_: SecurityException) {
            _statusText.value = "Permission needed to host Wi-Fi Direct group."
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(deviceAddress: String, deviceName: String) {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!hasRequiredPermission()) {
            _statusText.value = "Grant Nearby Wi-Fi Devices permission to connect."
            return
        }
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
            wps.setup = WpsInfo.PBC
        }
        _statusText.value = "Connecting directly to $deviceName…"
        try {
            mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _statusText.value = "Pairing initiated with $deviceName…"
                }
                override fun onFailure(reason: Int) {
                    _statusText.value = "Wi-Fi Direct connect failed (code $reason)."
                    Log.w(TAG, "connect failed: $reason")
                }
            })
        } catch (_: SecurityException) {
            _statusText.value = "Permission needed to connect via Wi-Fi Direct."
        }
    }

    fun disconnectGroup() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.removeGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _isGroupFormed.value = false
                    _isGroupOwner.value = false
                    _connectedHostIp.value = null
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

    @SuppressLint("MissingPermission")
    private fun requestPeers() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!hasRequiredPermission()) return
        try {
            mgr.requestPeers(ch, peerListListener)
        } catch (_: SecurityException) {
        }
    }

    fun shutdown() {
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
