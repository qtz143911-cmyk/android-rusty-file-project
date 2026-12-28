package com.rustyfiles.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.android.network.NearbyShareManager
import com.rustyfiles.android.toolbox.ToolboxEngine
import java.io.File

@Composable
private fun NearbyCanvasHeader(
    providerLabel: String,
    isOriginalSystem: Boolean
) {
    val inf = rememberInfiniteTransition(label = "nearby_hdr")
    val ring1 by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "nr1"
    )
    val ring2 by inf.animateFloat(
        initialValue = 0.60f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "nr2"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF0284C7), Color(0xFF2563EB), Color(0xFF0D9488))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(48.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f - 2f
                drawCircle(
                    color = Color.White.copy(alpha = (1f - ring1) * 0.70f),
                    radius = maxR * ring1,
                    center = c,
                    style = Stroke(width = 2.2f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = (1f - ring2) * 0.55f),
                    radius = maxR * ring2,
                    center = c,
                    style = Stroke(width = 1.8f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.25f),
                    radius = maxR * 0.44f,
                    center = c
                )
                drawCircle(
                    color = Color(0xFF7DD3FC),
                    radius = 5.5f,
                    center = c
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Nearby Share • Quick Share",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                text = providerLabel,
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isOriginalSystem) "Original Android system sharing" else "Uses Android Share Sheet",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun StatusPillChip(
    label: String,
    active: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = when (active) {
        true -> Color(0xFF22C55E)
        false -> Color(0xFFF59E0B)
        null -> Color(0xFF94A3B8)
    }
    val stateText = when (active) {
        true -> "ON"
        false -> "OFF"
        null -> "Check"
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(dotColor)
        )
        Text(
            text = "$label: $stateText",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
fun NearbyShareDialogContent(
    sendTarget: File? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val provider by NearbyShareManager.providerInfo.collectAsState()
    val notice by NearbyShareManager.lastNotice.collectAsState()
    val lastShared by NearbyShareManager.lastSharedLabel.collectAsState()

    var wifiOn by remember { mutableStateOf<Boolean?>(null) }
    var btOn by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(Unit) {
        NearbyShareManager.refreshState(context)
        wifiOn = NearbyShareManager.isWifiEnabled(context)
        btOn = NearbyShareManager.isBluetoothEnabled(context)
    }

    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            NearbyShareManager.sendContentUris(context, uris, preferDirectNearby = true)
        }
    }

    val currentProvider = provider ?: NearbyShareManager.detectNearbyProvider(context)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NearbyCanvasHeader(
            providerLabel = currentProvider.label,
            isOriginalSystem = currentProvider.isOriginalSystem
        )

        // Wi-Fi / Bluetooth readiness row (tappable to open Settings)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPillChip(
                label = "Wi-Fi",
                active = wifiOn,
                onClick = { NearbyShareManager.openWifiSettings(context) },
                modifier = Modifier.weight(1f)
            )
            StatusPillChip(
                label = "Bluetooth",
                active = btOn,
                onClick = { NearbyShareManager.openBluetoothSettings(context) },
                modifier = Modifier.weight(1f)
            )
        }

        if (sendTarget != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Ready to send",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = sendTarget.name,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ToolboxEngine.formatBytesReadable(sendTarget.length()),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    onClick = {
                        val res = NearbyShareManager.sendFiles(context, listOf(sendTarget), preferDirectNearby = true)
                        if (res.launched) onDismiss()
                    }
                ) {
                    Text("Send via Nearby Share", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val res = NearbyShareManager.sendFiles(context, listOf(sendTarget), preferDirectNearby = false)
                        if (res.launched) onDismiss()
                    }
                ) {
                    Text("Open Android Share Sheet", fontSize = 12.sp)
                }
            }
        } else {
            // Primary Send / Receive actions
            Button(
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                onClick = {
                    multiFilePicker.launch(arrayOf("*/*"))
                }
            ) {
                Text("Send Files with Nearby Share", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { NearbyShareManager.openReceiveMode(context) }
            ) {
                Text("Receive Files (Quick Share)", fontWeight = FontWeight.SemiBold)
            }
        }

        // Native Quick Share / Nearby Share Settings button
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { NearbyShareManager.openNearbySettings(context) }
        ) {
            Text("Quick Share Visibility & Settings", fontSize = 12.sp)
        }

        if (!notice.isNullOrBlank()) {
            Text(
                text = notice!!,
                fontSize = 11.5.sp,
                color = SkyAccent,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!lastShared.isNullOrBlank()) {
            Text(
                text = "Last sent: $lastShared",
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = "Uses Android's built-in Nearby Share / Quick Share (Wi-Fi + Bluetooth). For best speed, keep both devices unlocked with Wi-Fi and Bluetooth turned ON, and set visibility to Everyone or Contacts in Quick Share settings.",
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(2.dp))
        OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("Close")
        }
    }
}
