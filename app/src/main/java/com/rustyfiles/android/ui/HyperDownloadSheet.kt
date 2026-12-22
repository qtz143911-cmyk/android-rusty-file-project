package com.rustyfiles.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.android.network.DownloadStatus
import com.rustyfiles.android.network.DownloadTask
import com.rustyfiles.android.network.HyperDownloadManager
import com.rustyfiles.android.utils.FileOpener
import java.util.Locale

@Composable
fun HyperDownloadDialogContent(
    onOpenDownloadsFolder: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val installed by HyperDownloadManager.installed.collectAsState()
    val tasks by HyperDownloadManager.tasks.collectAsState()

    var urlText by remember { mutableStateOf("") }
    var shaText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Add-on toggle matching Settings -> Add-ons -> HyperDownload
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("HyperDownload Add-on", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Multi-connection downloads, pause/resume & SHA-256 check",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = installed,
                onCheckedChange = { HyperDownloadManager.setInstalled(context, it) }
            )
        }

        if (installed) {
            OutlinedTextField(
                value = urlText,
                onValueChange = { urlText = it },
                label = { Text("Direct HTTP/HTTPS URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = shaText,
                onValueChange = { shaText = it },
                label = { Text("Optional SHA-256 checksum") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (urlText.isNotBlank()) {
                            HyperDownloadManager.enqueue(context, urlText, sha256 = shaText)
                            urlText = ""
                            shaText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SkyDeep),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Start Download")
                }
                OutlinedButton(onClick = onOpenDownloadsFolder, modifier = Modifier.weight(1f)) {
                    Text("Open Folder")
                }
            }

            Text(
                "Downloads (${tasks.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (tasks.isEmpty()) {
                Text(
                    "Paste a URL above to download over up to 4 parallel connections.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                tasks.forEach { task ->
                    DownloadTaskCard(
                        task = task,
                        onPause = { HyperDownloadManager.pause(task.id) },
                        onResume = { HyperDownloadManager.start(task.id) },
                        onOpen = { FileOpener.openWithChooser(context, task.destPath) },
                        onRemove = { HyperDownloadManager.remove(task.id) }
                    )
                }
            }
        } else {
            Text(
                "HyperDownload is off by default. Turn on the switch above to enable multi-connection downloads.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(4.dp))
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Close")
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val progress = task.progress()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            task.fileName,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress = { if (task.status == DownloadStatus.COMPLETED) 1f else progress },
            modifier = Modifier.fillMaxWidth(),
            color = if (task.status == DownloadStatus.COMPLETED) Color(0xFF4ADE80) else SkyAccent
        )
        val meta = when (task.status) {
            DownloadStatus.DOWNLOADING ->
                "${(progress * 100).toInt()}% • ${task.formattedSpeed()} • ETA ${task.formattedEta()}"
            DownloadStatus.COMPLETED ->
                "Completed • ${formatDownloadSize(task.downloadedBytes)}"
            DownloadStatus.FAILED ->
                "Failed: ${task.error ?: "error"}"
            else ->
                "${task.status.label} • ${formatDownloadSize(task.downloadedBytes)}"
        }
        Text(
            meta,
            fontSize = 11.sp,
            color = if (task.status == DownloadStatus.FAILED) Color(0xFFF87171) else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            when (task.status) {
                DownloadStatus.DOWNLOADING -> {
                    OutlinedButton(onClick = onPause, modifier = Modifier.weight(1f)) {
                        Text("Pause", fontSize = 11.sp)
                    }
                }
                DownloadStatus.COMPLETED -> {
                    Button(onClick = onOpen, modifier = Modifier.weight(1f)) {
                        Text("Open", fontSize = 11.sp)
                    }
                }
                else -> {
                    Button(onClick = onResume, modifier = Modifier.weight(1f)) {
                        Text("Resume", fontSize = 11.sp)
                    }
                }
            }
            OutlinedButton(onClick = onRemove, modifier = Modifier.weight(1f)) {
                Text("Remove", fontSize = 11.sp)
            }
        }
    }
}

private fun formatDownloadSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.2f MB", mb)
    else String.format(Locale.US, "%.1f KB", bytes / 1024.0)
}
