package com.rustyfiles.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.cipherbeam.CipherBeamTransferStatus
import com.cipherbeam.QrPairingCodec
import java.io.File
import java.util.Locale

@Composable
fun CipherBeamDialogContent(
    sendTarget: File? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val enabled by CipherBeamManager.enabled.collectAsState()
    val transfer by CipherBeamManager.transfer.collectAsState()
    val p2pPeers by CipherBeamManager.p2pPeers.collectAsState()
    val isGroupFormed by CipherBeamManager.isGroupFormed.collectAsState()
    val isGroupOwner by CipherBeamManager.isGroupOwner.collectAsState()
    val connectedHostIp by CipherBeamManager.connectedHostIp.collectAsState()
    val connectedDevices by CipherBeamManager.connectedDevices.collectAsState()
    val groupNetworkName by CipherBeamManager.groupNetworkName.collectAsState()
    val thisDeviceName by CipherBeamManager.thisDeviceName.collectAsState()
    val thisDeviceAddress by CipherBeamManager.thisDeviceAddress.collectAsState()
    val p2pStatus by CipherBeamManager.p2pStatus.collectAsState()
    val notice by CipherBeamManager.lastNotice.collectAsState()

    var showMyQr by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<String?>(null) }

    val p2pPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val locGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            CipherBeamManager.hasP2pPermission()
        if (locGranted) {
            CipherBeamManager.refreshP2pState()
            when (pendingAction) {
                "host" -> CipherBeamManager.hostP2pGroup()
                "scan" -> CipherBeamManager.scanP2p()
            }
        } else {
            Toast.makeText(
                context,
                "Location & Wi-Fi Direct permissions are required.",
                Toast.LENGTH_SHORT
            ).show()
        }
        pendingAction = null
    }

    val cameraScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap == null) return@rememberLauncherForActivityResult
        val decoded = QrPairingCodec.decodeQrFromBitmap(bitmap)
        if (decoded != null) {
            if (!CipherBeamManager.hasP2pPermission()) {
                p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
            } else {
                CipherBeamManager.connectByQrText(decoded)
            }
        } else {
            Toast.makeText(context, "No CipherBeam QR code found in photo.", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraScanLauncher.launch(null)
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
                if (!CipherBeamManager.hasP2pPermission()) {
                    p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
                } else {
                    CipherBeamManager.connectByQrText(decoded)
                }
            } else {
                Toast.makeText(context, "Could not read a QR code from that image.", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open selected QR image.", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        CipherBeamManager.refreshP2pState()
    }

    val locationOn = CipherBeamManager.isLocationServiceEnabled()
    val hasPerms = CipherBeamManager.hasP2pPermission()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Native engine header badge
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0E2230),
            border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "CipherBeam • Wi-Fi Direct Only",
                    color = Color(0xFF22D3EE),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = CipherBeamManager.activeCryptoLabel,
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp
                )
                Text(
                    text = "Requires only Wi-Fi Direct + Location · 4× Turbo Lanes",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp
                )
            }
        }

        // Permission / Location status warning banner
        if (!hasPerms) {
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
                        text = "Grant Location & Wi-Fi Direct permissions.",
                        color = Color(0xFFFDE68A),
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            pendingAction = "scan"
                            p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
                        }
                    ) { Text("Allow", fontSize = 11.sp) }
                }
            }
        } else if (!locationOn) {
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
                        text = "Location (GPS) is OFF. Turn ON for Wi-Fi Direct.",
                        color = Color(0xFFFDE68A),
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            } catch (_: Exception) {
                            }
                        }
                    ) { Text("Enable", fontSize = 11.sp) }
                }
            }
        }

        // Current Wi-Fi Direct device & connected group status card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "This Device (Wi-Fi Direct)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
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
                Text(
                    text = thisDeviceName,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
                if (thisDeviceAddress.isNotBlank() && thisDeviceAddress != "02:00:00:00:00:00") {
                    Text(
                        text = "P2P Address: $thisDeviceAddress",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!groupNetworkName.isNullOrBlank()) {
                    Text(
                        text = "Group: $groupNetworkName",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (connectedDevices.isNotEmpty()) {
                    Text(
                        text = "Connected: ${connectedDevices.joinToString(", ")}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF22C55E)
                    )
                } else {
                    Text(
                        text = "No device currently connected via Wi-Fi Direct.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (sendTarget != null) {
            Text(
                text = "Ready to send: ${sendTarget.name}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Master Enable Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Enable Wi-Fi Direct", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(p2pStatus, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = enabled,
                onCheckedChange = { turnOn ->
                    if (turnOn && !CipherBeamManager.hasP2pPermission()) {
                        pendingAction = "scan"
                        p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
                    } else {
                        CipherBeamManager.setEnabled(context, turnOn)
                    }
                }
            )
        }

        // Active / Terminal Transfer Card
        if (transfer.status != CipherBeamTransferStatus.IDLE) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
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
                            text = if (transfer.isSending) "Sending ${transfer.fileName}" else "Receiving ${transfer.fileName}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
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

        // Wi-Fi Direct Actions (Connect / Host / Scan / Disconnect)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isGroupFormed) {
                if (!isGroupOwner && !connectedHostIp.isNullOrBlank() && sendTarget != null) {
                    Button(
                        onClick = { CipherBeamManager.sendFile(sendTarget, connectedHostIp) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Send File", maxLines = 1) }
                }
                OutlinedButton(
                    onClick = { CipherBeamManager.disconnectP2p() },
                    modifier = Modifier.weight(1f)
                ) { Text("Disconnect", maxLines = 1) }
            } else {
                FilledTonalButton(
                    onClick = {
                        if (CipherBeamManager.hasP2pPermission()) {
                            CipherBeamManager.hostP2pGroup()
                        } else {
                            pendingAction = "host"
                            p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Host P2P", maxLines = 1) }
                Button(
                    onClick = {
                        if (CipherBeamManager.hasP2pPermission()) {
                            CipherBeamManager.scanP2p()
                        } else {
                            pendingAction = "scan"
                            p2pPermLauncher.launch(CipherBeamManager.requiredP2pPermissions)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Scan P2P", maxLines = 1) }
            }
        }

        // QR Code Pairing Actions (My QR, Scan QR Camera, QR Image)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showMyQr = !showMyQr },
                modifier = Modifier.weight(1f)
            ) { Text(if (showMyQr) "Hide QR" else "My QR", maxLines = 1, fontSize = 12.sp) }
            Button(
                onClick = {
                    val camGranted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (camGranted) {
                        cameraScanLauncher.launch(null)
                    } else {
                        cameraPermLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text("Scan QR", maxLines = 1, fontSize = 12.sp) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { galleryQrLauncher.launch("image/*") },
                modifier = Modifier.weight(1f)
            ) { Text("QR from Gallery", maxLines = 1, fontSize = 11.sp) }
            OutlinedButton(
                onClick = { CipherBeamManager.testDirectLoopback(32) },
                enabled = !transfer.isActive,
                modifier = Modifier.weight(1f)
            ) { Text("Speed Test", maxLines = 1, fontSize = 11.sp) }
        }

        if (showMyQr) {
            val qrBmp = remember(thisDeviceName, thisDeviceAddress, connectedHostIp) {
                QrPairingCodec.generateQrBitmap(CipherBeamManager.getPairingUri(), 400)
            }
            if (qrBmp != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White
                    ) {
                        Image(
                            bitmap = qrBmp.asImageBitmap(),
                            contentDescription = "Wi-Fi Direct Pairing QR",
                            modifier = Modifier
                                .size(190.dp)
                                .padding(8.dp)
                        )
                    }
                    Text(
                        text = "Scan this QR from another device to pair via Wi-Fi Direct",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (!notice.isNullOrBlank()) {
            Text(
                text = notice!!,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Nearby Wi-Fi Direct Devices to Connect
        if (!isGroupFormed && p2pPeers.isNotEmpty()) {
            Text(
                text = "Nearby Wi-Fi Direct Devices",
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
            p2pPeers.forEach { dev ->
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
                                text = dev.deviceAddress,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Connect",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
