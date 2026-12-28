package com.rustyfiles.android.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rustyfiles.android.storage.DirectoryAnalysis
import com.rustyfiles.android.storage.StorageVolumeInfo
import com.rustyfiles.android.toolbox.ToolboxEngine
import java.io.File
import java.util.Locale

private val BAR_PALETTE = listOf(
    Color(0xFF6366F1), // Indigo
    Color(0xFF06B6D4), // Cyan
    Color(0xFF10B981), // Emerald
    Color(0xFFF59E0B), // Amber
    Color(0xFFF43F5E), // Rose
    Color(0xFF8B5CF6), // Violet
    Color(0xFF0EA5E9), // Sky
    Color(0xFF94A3B8)  // Slate (Other / Loose files)
)

private fun formatSmartSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    val gb = safe / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) {
        String.format(Locale.US, "%.2f GB", gb)
    } else {
        ToolboxEngine.formatBytesReadable(safe)
    }
}

private data class StorageBarItem(
    val label: String,
    val bytes: Long,
    val percent: Float,
    val color: Color,
    val path: String? = null
)

/**
 * Separate sleek floating Analyzer dock anchored at the bottom-left above the bottom nav bar.
 */
@Composable
fun AnalyzerBottomLeftDock(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color(0xFF6366F1).copy(alpha = 0.35f),
                spotColor = Color(0xFF06B6D4).copy(alpha = 0.40f)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF4F46E5), Color(0xFF0891B2))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(22.dp))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Canvas(modifier = Modifier.size(17.dp)) {
            val w = size.width
            val h = size.height
            val barH = h * 0.20f
            val widths = listOf(0.92f, 0.64f, 0.44f)
            val colors = listOf(Color(0xFFDCFA63), Color.White, Color.White.copy(alpha = 0.78f))
            widths.forEachIndexed { idx, frac ->
                val y = h * (0.10f + idx * 0.30f)
                val bw = w * frac
                drawRoundRect(
                    color = colors[idx],
                    topLeft = Offset(0f, y),
                    size = Size(bw, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                )
            }
        }
        Text(
            text = "Analyzer",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
    }
}

/**
 * Separate modern Canvas API Nearby Share / Quick Share dock button next to the Analyzer dock.
 */
@Composable
fun NearbyShareBottomDockButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "nearby_pulse")
    val pulse by inf.animateFloat(
        initialValue = 0.40f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nearby_wave_alpha"
    )
    Row(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color(0xFF0284C7).copy(alpha = 0.35f),
                spotColor = Color(0xFF0D9488).copy(alpha = 0.40f)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF0284C7), Color(0xFF0D9488))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Canvas(modifier = Modifier.size(17.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            drawCircle(color = Color.White, radius = maxR * 0.22f, center = c)
            drawCircle(
                color = Color.White.copy(alpha = pulse),
                radius = maxR * 0.54f,
                center = c,
                style = Stroke(width = 1.6.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = (1.30f - pulse).coerceIn(0.28f, 0.88f)),
                radius = maxR * 0.88f,
                center = c,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }
        Text(
            text = "Nearby",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
    }
}

/**
 * Modern Compose Canvas API Storage Analyzer dialog powered by the native Rust engine.
 * Includes animated Donut/Pie chart, Canvas proportional subfolder bar,
 * multi-select checkboxes for folders AND loose files, and a tabular
 * Cut / Copy / Move / Paste / Delete action grid.
 */
@Composable
fun StorageAnalyzerPieDialog(
    volume: StorageVolumeInfo?,
    volumes: List<StorageVolumeInfo> = emptyList(),
    onSelectVolume: (StorageVolumeInfo) -> Unit = {},
    currentPath: String,
    result: DirectoryAnalysis?,
    loading: Boolean,
    hasClipboard: Boolean,
    clipboardSummary: String?,
    initialShowVault: Boolean = false,
    onOpenVaultFolder: (String) -> Unit = {},
    onDrillDown: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onOpenFile: (File) -> Unit,
    onCopySelected: (List<File>) -> Unit,
    onCutSelected: (List<File>) -> Unit,
    onMoveSelected: (List<File>) -> Unit,
    onPasteHere: () -> Unit,
    onDeleteSelected: (List<File>) -> Unit,
    onRescan: () -> Unit,
    onDismiss: () -> Unit
) {
    var showVaultExtra by remember(initialShowVault) { mutableStateOf(initialShowVault) }
    val rootPath = volume?.rootPath ?: currentPath
    val canGoUp = !showVaultExtra && currentPath.isNotBlank() && currentPath != rootPath
    var selectedPaths by remember(currentPath, result) { mutableStateOf<Set<String>>(emptySet()) }

    fun toggleSelect(path: String) {
        val next = selectedPaths.toMutableSet()
        if (!next.add(path)) next.remove(path)
        selectedPaths = next
    }

    val bars = remember(result) {
        if (result == null || result.totalBytes <= 0L) return@remember emptyList<StorageBarItem>()
        val top = result.folders.take(6).mapIndexed { i, f ->
            StorageBarItem(
                label = f.name,
                bytes = f.totalBytes,
                percent = f.percentOfVolume,
                color = BAR_PALETTE[i % (BAR_PALETTE.size - 1)],
                path = f.path
            )
        }
        val otherFoldersBytes = result.folders.drop(6).sumOf { it.totalBytes }
        val otherBytes = otherFoldersBytes + result.looseFilesBytes
        val out = top.toMutableList()
        if (otherBytes > 0L) {
            out.add(
                StorageBarItem(
                    label = if (otherFoldersBytes > 0L) "Other" else "Files",
                    bytes = otherBytes,
                    percent = (otherBytes.toFloat() / result.totalBytes.coerceAtLeast(1L)).coerceIn(0f, 1f),
                    color = BAR_PALETTE.last()
                )
            )
        }
        out
    }

    var selectedBarIdx by remember(result) { mutableStateOf<Int?>(null) }
    var actionMenuExpanded by remember { mutableStateOf(false) }
    var animTarget by remember(result) { mutableStateOf(0f) }
    LaunchedEffect(result) { animTarget = 1f }
    val barGrowFactor by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "bar_grow"
    )

    val isRust = result?.engineUsed?.startsWith("Rust") == true
    val selectedFiles = remember(selectedPaths) {
        selectedPaths.map { File(it) }.filter { it.exists() }
    }

    val displayTitle = remember(showVaultExtra, currentPath, rootPath, volume) {
        if (showVaultExtra) {
            "Vault (Extra)"
        } else {
            val baseName = File(currentPath).name
            if (currentPath == rootPath || baseName.isBlank() || baseName == "0") {
                volume?.label?.takeIf { it.isNotBlank() && it != "0" } ?: "Internal Storage"
            } else {
                baseName
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 700.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canGoUp) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable(onClick = onNavigateUp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "←",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (showVaultExtra) "Private hidden storage • PIN protected"
                            else result?.engineUsed ?: "Scanning storage...",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showVaultExtra) Color(0xFF7C3AED)
                            else if (isRust) Color(0xFF10B981) else Color(0xFFD97706)
                        )
                    }
                    if (!showVaultExtra && selectedPaths.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${selectedPaths.size} sel",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Module Tabs: Storage Analyzer | Vault (Extra)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(false to "Storage Analyzer", true to "Vault (Extra)").forEach { (isVaultTab, label) ->
                            val active = showVaultExtra == isVaultTab
                            val tabBg = if (isVaultTab) Color(0xFF7C3AED) else Color(0xFF0891B2)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (active) tabBg else Color.Transparent)
                                    .clickable { showVaultExtra = isVaultTab }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (showVaultExtra) {
                        VaultDashboardScreen(
                            embedded = true,
                            onOpenVaultFolder = { vaultPath ->
                                onDismiss()
                                onOpenVaultFolder(vaultPath)
                            }
                        )
                    } else {
                        // Internal Storage / SD Card Switcher (50-50 width, smart GB sizing)
                        val showVolumes = if (volumes.isNotEmpty()) volumes else listOfNotNull(volume)
                        if (showVolumes.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                showVolumes.forEach { vol ->
                                    val isSelected = volume?.rootPath == vol.rootPath
                                    val isSd = vol.kind.name.contains("SD", ignoreCase = true) ||
                                        vol.label.contains("SD", ignoreCase = true)
                                    val title = if (isSd) "SD Card" else "Internal Storage"
                                    val usedText = formatSmartSize(vol.usedBytes)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (isSelected) Color(0xFF4F46E5) else Color.Transparent)
                                            .clickable(enabled = !isSelected) { onSelectVolume(vol) }
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = if (isSd) "SD • $title" else title,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "$usedText used",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSelected) Color.White.copy(alpha = 0.90f)
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                if (showVolumes.size == 1) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "SD Card",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "Not inserted",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (loading) {
                            Spacer(Modifier.height(20.dp))
                            CircularProgressIndicator(strokeWidth = 3.dp)
                            Text("Analyzing storage...", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(20.dp))
                        } else if (result == null) {
                            Text("Unable to read this folder.", fontSize = 13.sp)
                        } else {
                            // Compact Horizontal Bar Graph (replaces vertical bar chart, zero label clipping!)
                            val focused = selectedBarIdx?.let { bars.getOrNull(it) }
                            if (result.totalBytes > 0L && bars.isNotEmpty()) {
                                val maxBarBytes = bars.maxOf { it.bytes }.coerceAtLeast(1L)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color(0xFF0F172A), Color(0xFF172033))
                                            )
                                        )
                                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = focused?.label ?: "Total Used",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFFCBD5E1),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatSmartSize(focused?.bytes ?: result.totalBytes),
                                                fontSize = 16.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = focused?.color ?: Color(0xFFF8FAFC)
                                            )
                                        }
                                        Text(
                                            text = if (focused != null) {
                                                String.format(Locale.US, "%.1f%% of dir", focused.percent * 100f)
                                            } else {
                                                "${result.folders.size} dir · ${result.looseFiles.size} file"
                                            },
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = focused?.color ?: Color(0xFF38BDF8)
                                        )
                                    }

                                    // Compact horizontal bars — readable full names, sizes & percentages
                                    bars.forEachIndexed { idx, item ->
                                        val ratio = (item.bytes.toFloat() / maxBarBytes.toFloat()).coerceIn(0.03f, 1f)
                                        val isSel = selectedBarIdx == idx
                                        val barColor = if (selectedBarIdx == null || isSel) item.color else item.color.copy(alpha = 0.35f)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSel) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                                                .clickable {
                                                    selectedBarIdx = if (isSel) null else idx
                                                }
                                                .padding(vertical = 2.dp, horizontal = 2.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(barColor)
                                                )
                                                Text(
                                                    text = item.label,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Bold,
                                                    color = Color(0xFFF8FAFC),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "${formatSmartSize(item.bytes)} · ${String.format(Locale.US, "%.1f%%", item.percent * 100f)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = barColor,
                                                    maxLines = 1
                                                )
                                            }
                                            Canvas(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(7.dp)
                                            ) {
                                                val r = CornerRadius(size.height / 2f, size.height / 2f)
                                                drawRoundRect(
                                                    color = Color(0xFF1E293B),
                                                    size = size,
                                                    cornerRadius = r
                                                )
                                                val w = (size.width * ratio * barGrowFactor).coerceAtLeast(size.height)
                                                drawRoundRect(
                                                    color = barColor,
                                                    size = Size(w.coerceAtMost(size.width), size.height),
                                                    cornerRadius = r
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Single-line Action Bar: Cut | Copy | Move | More ▾ (popup menu)
                            val hasSel = selectedFiles.isNotEmpty()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnalyzerTableCell("Cut", Color(0xFF7C3AED), hasSel, Modifier.weight(1f)) {
                                    onCutSelected(selectedFiles)
                                    selectedPaths = emptySet()
                                }
                                AnalyzerTableDivider()
                                AnalyzerTableCell("Copy", Color(0xFF2563EB), hasSel, Modifier.weight(1f)) {
                                    onCopySelected(selectedFiles)
                                    selectedPaths = emptySet()
                                }
                                AnalyzerTableDivider()
                                AnalyzerTableCell("Move", Color(0xFF0891B2), hasSel, Modifier.weight(1f)) {
                                    onMoveSelected(selectedFiles)
                                    selectedPaths = emptySet()
                                }
                                AnalyzerTableDivider()
                                Box(modifier = Modifier.weight(1.08f)) {
                                    AnalyzerTableCell("More ▾", Color(0xFF059669), enabled = true, modifier = Modifier.fillMaxWidth()) {
                                        actionMenuExpanded = true
                                    }
                                    DropdownMenu(
                                        expanded = actionMenuExpanded,
                                        onDismissRequest = { actionMenuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (hasClipboard) "Paste (${clipboardSummary?.take(14) ?: "clip"})" else "Paste here",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (hasClipboard) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            },
                                            enabled = hasClipboard,
                                            onClick = {
                                                actionMenuExpanded = false
                                                onPasteHere()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (hasSel) "Permanent Delete (${selectedFiles.size})" else "Permanent Delete",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (hasSel) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            },
                                            enabled = hasSel,
                                            onClick = {
                                                actionMenuExpanded = false
                                                onDeleteSelected(selectedFiles)
                                                selectedPaths = emptySet()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Select All", fontSize = 13.sp) },
                                            enabled = result.folders.isNotEmpty() || result.looseFiles.isNotEmpty(),
                                            onClick = {
                                                actionMenuExpanded = false
                                                selectedPaths = (result.folders.map { it.path } + result.looseFiles.map { it.path }).toSet()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Clear Selection", fontSize = 13.sp) },
                                            enabled = hasSel,
                                            onClick = {
                                                actionMenuExpanded = false
                                                selectedPaths = emptySet()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Rescan", fontSize = 13.sp) },
                                            onClick = {
                                                actionMenuExpanded = false
                                                onRescan()
                                            }
                                        )
                                    }
                                }
                            }

                            // Subfolders section (compact gaps, readable DPI sizes)
                            if (result.folders.isNotEmpty()) {
                                Text(
                                    text = "Folders (${result.folders.size})",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp)
                                )
                                result.folders.forEachIndexed { idx, folder ->
                                    val barColor = BAR_PALETTE[idx % BAR_PALETTE.size]
                                    val isChecked = folder.path in selectedPaths
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isChecked) barColor.copy(alpha = 0.14f)
                                                else MaterialTheme.colorScheme.surfaceContainerLow
                                            )
                                            .border(
                                                1.dp,
                                                if (isChecked) barColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                                RoundedCornerShape(12.dp)
                                            )
                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AnalyzerCheckBox(isChecked, barColor) { toggleSelect(folder.path) }
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onDrillDown(folder.path) },
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "📁 ${folder.name}",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = formatSmartSize(folder.totalBytes),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = barColor,
                                                    maxLines = 1
                                                )
                                            }
                                            Canvas(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                            ) {
                                                drawRoundRect(
                                                    color = barColor.copy(alpha = 0.20f),
                                                    size = size,
                                                    cornerRadius = CornerRadius(4f, 4f)
                                                )
                                                drawRoundRect(
                                                    color = barColor,
                                                    size = Size(
                                                        (size.width * folder.percentOfVolume.coerceIn(0.02f, 1f)),
                                                        size.height
                                                    ),
                                                    cornerRadius = CornerRadius(4f, 4f)
                                                )
                                            }
                                            Text(
                                                text = "${folder.fileCount} files · ${folder.folderCount} sub · ${String.format(Locale.US, "%.1f%%", folder.percentOfVolume * 100f)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "›",
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = barColor,
                                            modifier = Modifier
                                                .clickable { onDrillDown(folder.path) }
                                                .padding(horizontal = 4.dp)
                                        )
                                    }
                                }
                            }

                            // Individual Files Inside This Folder
                            if (result.looseFiles.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = "Files in this folder (${result.looseFiles.size})",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                result.looseFiles.forEach { fileItem ->
                                    val isChecked = fileItem.path in selectedPaths
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                else MaterialTheme.colorScheme.surfaceContainerLow
                                            )
                                            .clickable { onOpenFile(File(fileItem.path)) }
                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AnalyzerCheckBox(isChecked, MaterialTheme.colorScheme.primary) {
                                            toggleSelect(fileItem.path)
                                        }
                                        Text("📄", fontSize = 15.sp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = fileItem.name,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatSmartSize(fileItem.sizeBytes),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            if (result.folders.isEmpty() && result.looseFiles.isEmpty()) {
                                Text(
                                    text = "This folder is empty.",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        }
                    }
                }

                // Compact Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Close", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    if (!showVaultExtra) {
                        OutlinedButton(enabled = !loading, onClick = onRescan) {
                            Text("Rescan", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyzerCheckBox(
    checked: Boolean,
    tint: Color,
    onToggle: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (checked) tint else Color.Transparent)
            .border(
                1.6.dp,
                if (checked) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun AnalyzerTableCell(
    label: String,
    color: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AnalyzerTableDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}
