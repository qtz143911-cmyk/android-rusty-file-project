package com.rustyfiles.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.wifi.p2p.WifiP2pDevice
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.cipherbeam.CipherBeamManager
import com.cipherbeam.CipherBeamOutgoingItem
import com.cipherbeam.CipherBeamTransferStatus
import com.cipherbeam.QrPairingCodec
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private enum class BeamMode { SEND, RECEIVE }

@Composable
fun CipherBeamDialogContent(
    sendTarget: File? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val enabled by CipherBeamManager.enabled.collectAsState()
    val autoAccept by CipherBeamManager.autoAccept.collectAsState()
    val transfer by CipherBeamManager.transfer.collectAsState()
    val p2pPeers by CipherBeamManager.p2pPeers.collectAsState()
    val isScanning by CipherBeamManager.isScanning.collectAsState()
    val connectedPeers by CipherBeamManager.connectedPeers.collectAsState()
    val isGroupFormed by CipherBeamManager.isGroupFormed.collectAsState()
    val isGroupOwner by CipherBeamManager.isGroupOwner.collectAsState()
    val connectedHostIp by CipherBeamManager.connectedHostIp.collectAsState()
    val connectedDevices by CipherBeamManager.connectedDevices.collectAsState()
    val groupNetworkName by CipherBeamManager.groupNetworkName.collectAsState()
    val groupPassphrase by CipherBeamManager.groupPassphrase.collectAsState()
    val thisDeviceName by CipherBeamManager.thisDeviceName.collectAsState()
    val thisDeviceAddress by CipherBeamManager.thisDeviceAddress.collectAsState()
    val p2pStatus by CipherBeamManager.p2pStatus.collectAsState()
    val notice by CipherBeamManager.lastNotice.collectAsState()

    var mode by remember {
        mutableStateOf(
            when {
                sendTarget != null -> BeamMode.SEND
                isGroupFormed && isGroupOwner -> BeamMode.RECEIVE
                else -> BeamMode.SEND
            }
        )
    }

    // Selected outgoing files queue (supports pre-attached file + multi-file / media picker)
    val selectedQueue = remember {
        mutableStateListOf<CipherBeamOutgoingItem>().apply {
            if (sendTarget != null && sendTarget.exists()) {
                add(CipherBeamManager.itemFromFile(sendTarget))
            }
        }
    }

    var showLiveScanner by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var pendingQrText by remember { mutableStateOf<String?>(null) }

    val p2pPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val locGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            CipherBeamManager.hasP2pPermission()
        if (locGranted) {
            CipherBeamManager.refreshP2pState()
            val queuedQr = pendingQrText
            pendingQrText = null
            when {
                queuedQr != null -> CipherBeamManager.connectByQrText(queuedQr)
                pendingAction == "host" -> CipherBeamManager.hostP2pGroup()
                pendingAction == "scan" -> CipherBeamManager.scanP2p(resetFirst = true)
            }
        } else {
            Toast.makeText(
                context,
                "Location & Nearby Wi-Fi permissions are required for Wi-Fi Direct.",
                Toast.LENGTH_SHORT
            ).show()
        }
        pendingAction = null
    }

    val handleQrDecoded: (String) -> Unit = { decoded ->
        showLiveScanner = false
        val parsed = QrPairingCodec.decodeP2p(decoded)
        if (parsed == null) {
            Toast.makeText(context, "Not a CipherBeam Wi-Fi Direct QR code.", Toast.LENGTH_SHORT).show()
        } else if (!CipherBeamManager.hasP2pPermission()) {
            pendingQrText = decoded
            p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
        } else {
            CipherBeamManager.connectByQrText(decoded)
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showLiveScanner = true
        } else {
            Toast.makeText(context, "Camera permission is needed to scan QR codes.", Toast.LENGTH_SHORT).show()
        }
    }

    val galleryQrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            }
            val decoded = bmp?.let { QrPairingCodec.decodeQrFromBitmap(it) }
            if (decoded != null) {
                handleQrDecoded(decoded)
            } else {
                Toast.makeText(context, "No CipherBeam QR found in that image.", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open selected QR image.", Toast.LENGTH_SHORT).show()
        }
    }

    val pickFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val resolved = CipherBeamManager.resolveUris(context, uris)
            val existingKeys = selectedQueue.map { "${it.name}:${it.sizeBytes}" }.toSet()
            resolved.forEach { item ->
                if ("${item.name}:${item.sizeBytes}" !in existingKeys) {
                    selectedQueue.add(item)
                }
            }
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val resolved = CipherBeamManager.resolveUris(context, uris)
            val existingKeys = selectedQueue.map { "${it.name}:${it.sizeBytes}" }.toSet()
            resolved.forEach { item ->
                if ("${item.name}:${item.sizeBytes}" !in existingKeys) {
                    selectedQueue.add(item)
                }
            }
        }
    }

    // Auto-start Receive host group or Send peer discovery when switching modes (if permitted)
    LaunchedEffect(mode) {
        CipherBeamManager.refreshP2pState()
        if (CipherBeamManager.hasP2pPermission() && CipherBeamManager.isLocationServiceEnabled()) {
            if (mode == BeamMode.RECEIVE) {
                if (!isGroupFormed || !isGroupOwner) {
                    CipherBeamManager.hostP2pGroup()
                }
            } else if (!isGroupFormed) {
                CipherBeamManager.scanP2p(resetFirst = false)
            }
        }
    }

    // Gentle periodic P2P rescan while in Send mode and not yet connected
    LaunchedEffect(mode, isGroupFormed) {
        while (mode == BeamMode.SEND && !isGroupFormed) {
            delay(14_000L)
            if (CipherBeamManager.hasP2pPermission() &&
                CipherBeamManager.isLocationServiceEnabled() &&
                CipherBeamManager.isWifiRadioEnabled()
            ) {
                CipherBeamManager.scanP2p(resetFirst = false)
            }
        }
    }

    if (showLiveScanner) {
        LiveQrScannerDialog(
            onQrDecoded = handleQrDecoded,
            onPickFromGallery = {
                showLiveScanner = false
                galleryQrLauncher.launch("image/*")
            },
            onDismiss = { showLiveScanner = false }
        )
    }

    val locationOn = CipherBeamManager.isLocationServiceEnabled()
    val wifiOn = CipherBeamManager.isWifiRadioEnabled()
    val hasPerms = CipherBeamManager.hasP2pPermission()
    val targetPeer = CipherBeamManager.defaultTargetPeer()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Send / Receive segmented mode selector
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModePillButton(
                    label = "Send",
                    selected = mode == BeamMode.SEND,
                    accent = Color(0xFF0EA5E9),
                    onClick = { mode = BeamMode.SEND },
                    modifier = Modifier.weight(1f)
                )
                ModePillButton(
                    label = "Receive",
                    selected = mode == BeamMode.RECEIVE,
                    accent = Color(0xFF10B981),
                    onClick = { mode = BeamMode.RECEIVE },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Permission / Location / Wi-Fi radio banners
        if (!hasPerms) {
            WarningActionBanner(
                text = "Grant Location & Wi-Fi Direct permissions.",
                actionLabel = "Allow",
                onAction = {
                    pendingAction = if (mode == BeamMode.RECEIVE) "host" else "scan"
                    p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
                }
            )
        } else if (!wifiOn) {
            WarningActionBanner(
                text = "Turn ON Wi-Fi switch (no router/internet needed).",
                actionLabel = "Wi-Fi",
                onAction = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                    } catch (_: Exception) {
                    }
                }
            )
        } else if (!locationOn) {
            WarningActionBanner(
                text = "Turn ON Location (GPS) for Wi-Fi Direct.",
                actionLabel = "Enable",
                onAction = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    } catch (_: Exception) {
                    }
                }
            )
        }

        // Active / Terminal Transfer Progress Card
        if (transfer.status != CipherBeamTransferStatus.IDLE) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val avgMb = transfer.averageBytesPerSecond / 1_048_576.0
                    val peakMb = transfer.peakBytesPerSecond / 1_048_576.0
                    val pct = (transfer.progress * 100).toInt().coerceIn(0, 100)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${if (transfer.isSending) "Sending" else "Receiving"} (${transfer.fileIndex}/${transfer.totalFiles}) ${transfer.fileName}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("$pct%", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    LinearProgressIndicator(
                        progress = { transfer.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = String.format(Locale.US, "AVERAGE: %.2f MB/s", avgMb),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(Locale.US, "PEAK: %.2f MB/s", peakMb),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = transfer.message,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (transfer.isActive) {
                            OutlinedButton(
                                onClick = { CipherBeamManager.cancelTransfer() },
                                modifier = Modifier.weight(1f)
                            ) { Text("Cancel") }
                        } else {
                            OutlinedButton(
                                onClick = { CipherBeamManager.dismissTransfer() },
                                modifier = Modifier.weight(1f)
                            ) { Text("Clear") }
                        }
                    }
                }
            }
        }

        // Current Device & Connected Wi-Fi Direct Group Status
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "This Device: $thisDeviceName",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = when {
                            isGroupFormed && isGroupOwner -> "HOSTING"
                            isGroupFormed -> "CONNECTED"
                            else -> "STANDBY"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (isGroupFormed) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (thisDeviceAddress.isNotBlank() && thisDeviceAddress != "02:00:00:00:00:00") {
                    Text(
                        text = "MAC: $thisDeviceAddress",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val peerSummary = when {
                    connectedPeers.isNotEmpty() -> connectedPeers.joinToString(", ") { it.name }
                    connectedDevices.isNotEmpty() -> connectedDevices.joinToString(", ")
                    else -> null
                }
                if (peerSummary != null) {
                    Text(
                        text = "Connected: $peerSummary",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF22C55E)
                    )
                } else {
                    Text(
                        text = p2pStatus,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isGroupFormed) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { CipherBeamManager.disconnectP2p() }) {
                            Text("Disconnect", fontSize = 11.sp, color = Color(0xFFF87171))
                        }
                    }
                }
            }
        }

        if (mode == BeamMode.SEND) {
            // ── SEND MODE: File Selection + Scan QR + Nearby P2P Devices ─────────
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedQueue.isEmpty()) "1. Select Files to Share"
                            else "Selected Files (${selectedQueue.size})",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        if (selectedQueue.isNotEmpty()) {
                            TextButton(onClick = { selectedQueue.clear() }) {
                                Text("Clear", fontSize = 11.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { pickFilesLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Pick Files", maxLines = 1, fontSize = 12.sp) }
                        FilledTonalButton(
                            onClick = {
                                pickMediaLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Media", maxLines = 1, fontSize = 12.sp) }
                    }

                    if (selectedQueue.isNotEmpty()) {
                        val totalBytes = selectedQueue.sumOf { it.sizeBytes }
                        selectedQueue.take(4).forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatBytesShort(item.sizeBytes),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "×",
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clickable { selectedQueue.remove(item) }
                                        .padding(horizontal = 6.dp)
                                )
                            }
                        }
                        if (selectedQueue.size > 4) {
                            Text(
                                text = "+${selectedQueue.size - 4} more file(s) · Total ${formatBytesShort(totalBytes)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Total: ${formatBytesShort(totalBytes)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 2. Connect & Send Controls
            if (targetPeer != null && selectedQueue.isNotEmpty()) {
                Button(
                    onClick = { CipherBeamManager.sendItems(selectedQueue.toList(), targetPeer.host) },
                    enabled = !transfer.isActive,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text(
                        text = "Send ${selectedQueue.size} File(s) to ${targetPeer.name}",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val camGranted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (camGranted) {
                            showLiveScanner = true
                        } else {
                            cameraPermLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Scan QR to Connect", maxLines = 1, fontSize = 12.sp) }

                OutlinedButton(
                    onClick = { galleryQrLauncher.launch("image/*") },
                    modifier = Modifier.width(86.dp)
                ) { Text("Gallery", maxLines = 1, fontSize = 11.sp) }
            }

            // Always show Nearby Wi-Fi Direct Devices section in Send mode!
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Nearby Wi-Fi Direct Devices",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                if (CipherBeamManager.hasP2pPermission()) {
                                    CipherBeamManager.scanP2p(resetFirst = true)
                                } else {
                                    pendingAction = "scan"
                                    p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
                                }
                            }
                        ) {
                            Text(if (isScanning) "Scanning…" else "Scan", fontSize = 11.sp)
                        }
                    }

                    if (p2pPeers.isEmpty()) {
                        Text(
                            text = "No nearby Wi-Fi Direct devices found yet. Open CipherBeam → Receive on the other phone, then tap Scan QR (fastest) or Scan.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        p2pPeers.forEach { dev ->
                            val statusLabel = p2pDeviceStatusText(dev.status)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { CipherBeamManager.connectP2pDevice(dev) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dev.deviceName.ifBlank { "Wi-Fi Direct Device" },
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = statusLabel,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (dev.status == WifiP2pDevice.CONNECTED) "Connected" else "Connect",
                                        color = if (dev.status == WifiP2pDevice.CONNECTED) Color(0xFF22C55E) else MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // ── RECEIVE MODE: Auto Host Group + Prominent Direct QR ──────────────
            val hasCreds = !groupNetworkName.isNullOrBlank() && !groupPassphrase.isNullOrBlank()
            val qrUri = remember(thisDeviceName, thisDeviceAddress, groupNetworkName, groupPassphrase, connectedHostIp) {
                CipherBeamManager.getPairingUri()
            }
            val qrBmp = remember(qrUri) {
                QrPairingCodec.generateQrBitmap(qrUri, 440)
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0B1F1B),
                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (hasCreds) "Ready to Receive • Scan This QR" else "Starting Wi-Fi Direct Host…",
                        color = Color(0xFF34D399),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    if (qrBmp != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White
                        ) {
                            Image(
                                bitmap = qrBmp.asImageBitmap(),
                                contentDescription = "Wi-Fi Direct Receive QR",
                                modifier = Modifier
                                    .size(200.dp)
                                    .padding(10.dp)
                            )
                        }
                    }
                    if (!groupNetworkName.isNullOrBlank()) {
                        Text(
                            text = "Group: $groupNetworkName",
                            color = Color(0xFFD1FAE5),
                            fontSize = 11.sp
                        )
                    }
                    if (!groupPassphrase.isNullOrBlank()) {
                        Text(
                            text = "Key: $groupPassphrase",
                            color = Color(0xFFA7F3D0),
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        text = if (hasCreds) {
                            "Direct SSID + WPA2 key embedded · instant pairing on Android 10+"
                        } else {
                            "Waiting for Wi-Fi Direct group credentials…"
                        },
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp
                    )
                    if (!isGroupFormed || !isGroupOwner) {
                        Button(
                            onClick = {
                                if (CipherBeamManager.hasP2pPermission()) {
                                    CipherBeamManager.hostP2pGroup()
                                } else {
                                    pendingAction = "host"
                                    p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                        ) {
                            Text("Start Receive Host")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-accept incoming files", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text(
                        text = "Saves directly to Downloads/CipherBeam",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoAccept,
                    onCheckedChange = { CipherBeamManager.setAutoAccept(it) }
                )
            }
        }

        // Utility Footer (Loopback Speed Test + Engine Badge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = CipherBeamManager.activeCryptoLabel,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = { CipherBeamManager.testDirectLoopback(32) },
                enabled = !transfer.isActive
            ) {
                Text("Speed Test", fontSize = 11.sp)
            }
        }

        if (!notice.isNullOrBlank()) {
            Text(
                text = notice!!,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ModePillButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WarningActionBanner(
    text: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF3B240C),
        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                color = Color(0xFFFDE68A),
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(onClick = onAction) {
                Text(actionLabel, fontSize = 11.sp)
            }
        }
    }
}

private fun p2pDeviceStatusText(status: Int): String = when (status) {
    WifiP2pDevice.CONNECTED -> "Connected"
    WifiP2pDevice.INVITED -> "Invitation pending…"
    WifiP2pDevice.FAILED -> "Previous attempt failed"
    WifiP2pDevice.AVAILABLE -> "Available to connect"
    WifiP2pDevice.UNAVAILABLE -> "Unavailable"
    else -> "Wi-Fi Direct peer"
}

private fun formatBytesShort(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}
