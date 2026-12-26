package com.rustyfiles.android.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.android.network.FerryDevice
import com.rustyfiles.android.network.FerryManager
import com.rustyfiles.android.network.FerryVisibility
import java.io.File
import java.util.Locale

@Composable
private fun FerryCanvasRadarHeader(
    active: Boolean,
    deviceCount: Int
) {
    val inf = rememberInfiniteTransition(label = "ferry_radar_hdr")
    val ring1 by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "r1"
    )
    val ring2 by inf.animateFloat(
        initialValue = 0.60f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "r2"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = if (active) listOf(Color(0xFFEA580C), Color(0xFFF59E0B))
                    else listOf(Color(0xFF1E293B), Color(0xFF334155))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(48.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f - 2f
                drawCircle(
                    color = Color.White.copy(alpha = if (active) (1f - ring1) * 0.65f else 0.18f),
                    radius = maxR * ring1,
                    center = c,
                    style = Stroke(width = 2.2f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = if (active) (1f - ring2) * 0.55f else 0.12f),
                    radius = maxR * ring2,
                    center = c,
                    style = Stroke(width = 1.8f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = if (active) 0.28f else 0.12f),
                    radius = maxR * 0.42f,
                    center = c
                )
                drawCircle(
                    color = if (active) Color(0xFFDCFA63) else Color.White.copy(alpha = 0.7f),
                    radius = 5.5f,
                    center = c
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (active) "Ferry Radar Active" else "Ferry Standby",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                text = if (active) "$deviceCount nearby device${if (deviceCount == 1) "" else "s"} on Wi-Fi / LAN"
                else "Enable Ferry to discover local devices",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
fun FerrySettingsDialogContent(
    sendTarget: File? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val enabled by FerryManager.enabled.collectAsState()
    val visibility by FerryManager.visibility.collectAsState()
    val devices by FerryManager.devices.collectAsState()
    val transfer by FerryManager.transfer.collectAsState()
    val pairingCode by FerryManager.activePairingCode.collectAsState()
    val notice by FerryManager.lastNotice.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FerryCanvasRadarHeader(active = enabled, deviceCount = devices.size)

        if (sendTarget != null) {
            Text(
                text = "Send \"${sendTarget.name}\" with Ferry",
                style = MaterialTheme.typography.titleSmall,
                color = RustAmber,
                fontWeight = FontWeight.Bold
            )
        }

        // Toggle row matching RustyFiles Settings -> Ferry
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Use Ferry", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Direct Wi-Fi/LAN transfer with SHA-256 verification",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { FerryManager.setEnabled(context, it) }
            )
        }

        // Visibility options
        Text(
            "Who can see this device",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FerryVisibility.entries.forEach { mode ->
                val selected = visibility == mode
                val shape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(
                            if (selected) RustOrange.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        .border(
                            1.dp,
                            if (selected) RustAmber else MaterialTheme.colorScheme.outlineVariant,
                            shape
                        )
                        .clickable { FerryManager.setVisibility(context, mode) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when (mode) {
                            FerryVisibility.NO_ONE -> "No one"
                            FerryVisibility.PAIRED_ONLY -> "Paired"
                            FerryVisibility.EVERYONE_10_MIN -> "Everyone"
                        },
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) RustAmber else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (pairingCode != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SkyDeep.copy(alpha = 0.20f))
                    .border(1.dp, SkyAccent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("6-digit Pairing Code", fontSize = 11.sp, color = SkyAccent)
                    Text(pairingCode!!, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        if (transfer.active) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "${transfer.direction}: ${transfer.peerName}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                val progress = if (transfer.totalBytes > 0L) {
                    (transfer.transferredBytes.toFloat() / transfer.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                if (transfer.totalBytes > 0L) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text(
                        String.format(Locale.US, "%.0f%% • %.2f MB/s • %s", progress * 100f, transfer.speedMbps, transfer.fileName),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(transfer.statusMessage, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (!notice.isNullOrBlank()) {
            Text(
                text = notice!!,
                fontSize = 12.sp,
                color = SkyAccent,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text(
            "Nearby devices (${devices.size})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!enabled) {
            Text(
                "Turn on Ferry to discover other RustyFiles devices on the same Wi-Fi network.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (devices.isEmpty()) {
            Text(
                "Searching local Wi-Fi (UDP 47891)… Open Ferry on another device to connect.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            devices.forEach { dev ->
                FerryDeviceCard(
                    device = dev,
                    sendTarget = sendTarget,
                    onPair = {
                        FerryManager.generatePairingCode(dev)
                        FerryManager.markDevicePaired(context, dev)
                    },
                    onUnpair = { FerryManager.unpairDevice(context, dev) },
                    onTestSpeed = { FerryManager.testSpeed(dev) },
                    onSend = {
                        if (sendTarget != null) {
                            FerryManager.sendFile(dev, sendTarget)
                        }
                    }
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Close")
        }
    }
}

@Composable
private fun FerryDeviceCard(
    device: FerryDevice,
    sendTarget: File?,
    onPair: () -> Unit,
    onUnpair: () -> Unit,
    onTestSpeed: () -> Unit,
    onSend: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(device.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                val speedText = device.estimatedMbps?.let { String.format(Locale.US, " • %.1f MB/s", it) } ?: ""
                val trustText = if (device.trusted) "Trusted" else "Unpaired"
                Text(
                    "${device.platform} • $trustText • ${device.host}$speedText",
                    fontSize = 11.sp,
                    color = if (device.trusted) Color(0xFF4ADE80) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onTestSpeed, modifier = Modifier.weight(1f)) {
                Text("Test speed", fontSize = 11.sp, maxLines = 1)
            }
            if (sendTarget != null) {
                Button(
                    onClick = onSend,
                    colors = ButtonDefaults.buttonColors(containerColor = RustOrange),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Send", fontSize = 11.sp, maxLines = 1)
                }
            } else if (device.trusted) {
                OutlinedButton(onClick = onUnpair, modifier = Modifier.weight(1f)) {
                    Text("Unpair", fontSize = 11.sp, maxLines = 1)
                }
            } else {
                Button(
                    onClick = onPair,
                    colors = ButtonDefaults.buttonColors(containerColor = SkyDeep),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Pair", fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}
