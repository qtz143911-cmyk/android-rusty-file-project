package com.rustyfiles.android.ui

import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.android.network.NearbyShareManager
import com.rustyfiles.android.toolbox.ToolboxEngine
import com.rustyfiles.android.utils.ShareManager
import com.rustyfiles.android.utils.SharePlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class ShareEntryNode(
    val file: File,
    val depth: Int
)

@Composable
fun ShareItemsDialog(
    targets: List<File>,
    onSendWithNearby: ((List<File>) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val hasFolders = remember(targets) { targets.any { it.isDirectory } }
    var shareAsZip by remember(targets) { mutableStateOf(hasFolders) }
    var busyPlatform by remember { mutableStateOf<SharePlatform?>(null) }

    // Allow users to pick/deselect individual subfolders and files within selected folders
    var expandedFolders by remember(targets) { mutableStateOf<Set<String>>(emptySet()) }
    var checkedPaths by remember(targets) {
        mutableStateOf(targets.map { it.absolutePath }.toSet())
    }

    val activeTargets = remember(targets, checkedPaths) {
        targets.filter { it.absolutePath in checkedPaths }
    }

    var scanSummary by remember(targets) { mutableStateOf<String>("Scanning contents...") }
    var resolvedFiles by remember(targets) { mutableStateOf<List<File>>(emptyList()) }

    // Flatten visible tree (selected folders + expanded children)
    val visibleNodes = remember(targets, expandedFolders) {
        val out = mutableListOf<ShareEntryNode>()
        fun add(file: File, depth: Int) {
            out.add(ShareEntryNode(file, depth))
            if (file.isDirectory && file.absolutePath in expandedFolders && depth < 4) {
                file.listFiles()
                    ?.filter { !it.name.startsWith(".") }
                    ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                    ?.take(60)
                    ?.forEach { child -> add(child, depth + 1) }
            }
        }
        targets.forEach { add(it, 0) }
        out
    }

    // Track individually checked nested items when a user expands & toggles inside a folder
    val effectiveTargets = remember(visibleNodes, checkedPaths, targets) {
        val checked = visibleNodes.map { it.file }.filter { it.absolutePath in checkedPaths }
        if (checked.isNotEmpty()) checked else targets.filter { it.absolutePath in checkedPaths }
    }

    LaunchedEffect(effectiveTargets) {
        val res = withContext(Dispatchers.IO) {
            ShareManager.collectFilesRecursively(effectiveTargets)
        }
        resolvedFiles = res.files
        scanSummary = buildString {
            if (res.folderCount > 0) append("${res.folderCount} folder(s) · ")
            append("${res.files.size} file(s) · ${ToolboxEngine.formatBytesReadable(res.totalBytes)}")
        }
    }

    fun triggerShare(platform: SharePlatform) {
        if (effectiveTargets.isEmpty()) {
            Toast.makeText(context, "Select at least one folder or file", Toast.LENGTH_SHORT).show()
            return
        }
        busyPlatform = platform
        scope.launch {
            val filesToSend = if (shareAsZip) {
                withContext(Dispatchers.IO) {
                    try {
                        val zip = ShareManager.createShareZip(
                            cacheDir = context.cacheDir,
                            targets = effectiveTargets,
                            zipNameHint = ShareManager.buildZipName(effectiveTargets)
                        )
                        listOf(zip)
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
            } else {
                resolvedFiles
            }
            busyPlatform = null
            if (filesToSend.isEmpty()) {
                Toast.makeText(context, "No files found inside selected folder(s)", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val ok = ShareManager.launchShare(
                context = context,
                files = filesToSend,
                platform = platform,
                title = "Share ${effectiveTargets.size} item(s)"
            )
            if (ok) onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = { if (busyPlatform == null) onDismiss() },
        title = {
            Column {
                Text(
                    text = if (targets.size == 1) "Share ${targets.first().name}" else "Share ${targets.size} items",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = scanSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Share Mode Selector: Direct files vs ZIP (great for folders & subfolders)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(false to "Direct files", true to "As ZIP folder").forEach { (isZip, label) ->
                        val active = shareAsZip == isZip
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { shareAsZip = isZip }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Expandable folder/subfolder selection list
                Text(
                    text = if (hasFolders) "Selected items (tap folder to pick inside)" else "Selected files",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    visibleNodes.forEach { node ->
                        val file = node.file
                        val path = file.absolutePath
                        val isChecked = path in checkedPaths
                        val isExpanded = path in expandedFolders
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    val next = checkedPaths.toMutableSet()
                                    if (isChecked) next.remove(path) else next.add(path)
                                    checkedPaths = next
                                }
                                .padding(
                                    start = (6 + node.depth * 14).dp,
                                    end = 6.dp,
                                    top = 5.dp,
                                    bottom = 5.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(
                                        if (isChecked) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    )
                                    .border(
                                        1.5.dp,
                                        if (isChecked) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        RoundedCornerShape(5.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isChecked) {
                                    Text("✓", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            Text(
                                text = if (file.isDirectory) "📁" else "📄",
                                fontSize = 13.sp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (file.isDirectory) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!file.isDirectory) {
                                    Text(
                                        text = ToolboxEngine.formatBytesReadable(file.length()),
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (file.isDirectory) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            expandedFolders = if (isExpanded) expandedFolders - path
                                            else expandedFolders + path
                                        }
                                ) {
                                    Text(
                                        text = if (isExpanded) "Hide" else "Open",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Android Original Nearby Share / Quick Share (direct multi-file or ZIP for folders)
                var nearbyPreparing by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                colors = listOf(Color(0xFF0284C7), Color(0xFF0D9488))
                            )
                        )
                        .clickable(enabled = busyPlatform == null && !nearbyPreparing) {
                            if (effectiveTargets.isEmpty()) {
                                Toast.makeText(context, "Select at least one folder or file", Toast.LENGTH_SHORT).show()
                                return@clickable
                            }
                            nearbyPreparing = true
                            scope.launch {
                                val filesToSend = if (shareAsZip) {
                                    withContext(Dispatchers.IO) {
                                        runCatching {
                                            listOf(
                                                ShareManager.createShareZip(
                                                    cacheDir = context.cacheDir,
                                                    targets = effectiveTargets,
                                                    zipNameHint = ShareManager.buildZipName(effectiveTargets)
                                                )
                                            )
                                        }.getOrDefault(emptyList())
                                    }
                                } else {
                                    resolvedFiles
                                }
                                nearbyPreparing = false
                                if (filesToSend.isEmpty()) {
                                    Toast.makeText(context, "No files found inside selected folder(s)", Toast.LENGTH_SHORT).show()
                                    return@launch
                                }
                                if (onSendWithNearby != null) {
                                    onSendWithNearby(filesToSend)
                                } else {
                                    val res = NearbyShareManager.sendFiles(context, filesToSend, preferDirectNearby = true)
                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    if (res.launched) onDismiss()
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (nearbyPreparing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Text("((•))", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Nearby Share • Quick Share",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (nearbyPreparing) "Preparing files for Quick Share..."
                            else if (shareAsZip) "Send as ZIP via original Android Quick Share"
                            else "Send directly via original Android Quick Share",
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                    Text("→", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                // Platform picker grid (WhatsApp, WA Biz, Instagram, Telegram, Gmail, Drive, Bluetooth, More)
                Text(
                    text = "Share to platform",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (busyPlatform != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = if (shareAsZip) "Packing ZIP for ${busyPlatform!!.label}..."
                            else "Opening ${busyPlatform!!.label}...",
                            fontSize = 12.sp
                        )
                    }
                }
                SharePlatform.entries.chunked(4).forEach { rowPlatforms ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowPlatforms.forEach { platform ->
                            val installed = remember(platform) {
                                ShareManager.isAppInstalled(context, platform.packageName)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .alpha(if (installed) 1f else 0.55f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = busyPlatform == null) { triggerShare(platform) }
                                    .padding(vertical = 6.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(platform.brandColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = platform.shortBadge,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = platform.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(enabled = busyPlatform == null, onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
