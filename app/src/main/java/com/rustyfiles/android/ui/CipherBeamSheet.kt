package com.rustyfiles.android.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
    val p2pStatus by CipherBeamManager.p2pStatus.collectAsState()
    val notice by CipherBeamManager.lastNotice.collectAsState()

    var showQr by remember { mutableStateOf(false) }

    val requiredPerm = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            Manifest.permission.ACCESS_FINE_LOCATION
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            CipherBeamManager.scanP2p()
        }
    }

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
                    text = "4x Turbo Lanes · Resume-from-Offset · Zero Router Needed",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp
                )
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

        // Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Enable CipherBeam P2P", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(p2pStatus, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = enabled,
                onCheckedChange = { CipherBeamManager.setEnabled(context, it) }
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
                            text = String.format(Locale.US, "AVG: %.2f MB/s", avgMb),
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

        // Wi-Fi Direct Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isGroupFormed) {
                if (!isGroupOwner && !connectedHostIp.isNullOrBlank() && sendTarget != null) {
                    Button(
                        onClick = { CipherBeamManager.sendFile(sendTarget, connectedHostIp) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Send Now", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { CipherBeamManager.disconnectP2p() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Disconnect P2P", maxLines = 1)
                }
            } else {
                FilledTonalButton(
                    onClick = {
                        if (CipherBeamManager.hasP2pPermission()) {
                            CipherBeamManager.hostP2pGroup()
                        } else {
                            permLauncher.launch(requiredPerm)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Host P2P", maxLines = 1)
                }
                Button(
                    onClick = {
                        if (CipherBeamManager.hasP2pPermission()) {
                            CipherBeamManager.scanP2p()
                        } else {
                            permLauncher.launch(requiredPerm)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Scan P2P", maxLines = 1)
                }
            }
        }

        // Utility row: QR Pairing + Loopback Speed Test
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showQr = !showQr },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (showQr) "Hide QR" else "Show QR", maxLines = 1)
            }
            OutlinedButton(
                onClick = { CipherBeamManager.testDirectLoopback(32) },
                enabled = !transfer.isActive,
                modifier = Modifier.weight(1f)
            ) {
                Text("Speed Test", maxLines = 1)
            }
        }

        if (showQr) {
            val qrBmp = remember(isGroupFormed, connectedHostIp) {
                QrPairingCodec.generateQrBitmap(CipherBeamManager.getPairingUri(), 360)
            }
            if (qrBmp != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Image(
                        bitmap = qrBmp.asImageBitmap(),
                        contentDescription = "CipherBeam Wi-Fi Direct QR",
                        modifier = Modifier
                            .size(180.dp)
                            .padding(8.dp)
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

        // Wi-Fi Direct Peer List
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
