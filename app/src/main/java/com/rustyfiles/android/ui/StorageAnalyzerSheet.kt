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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.android.storage.DirectoryAnalysis
import com.rustyfiles.android.storage.StorageVolumeInfo
import com.rustyfiles.android.toolbox.ToolboxEngine
import java.io.File
import java.util.Locale

private val PIE_PALETTE = listOf(
    Color(0xFF6366F1), // Indigo
    Color(0xFF06B6D4), // Cyan
    Color(0xFF10B981), // Emerald
    Color(0xFFF59E0B), // Amber
    Color(0xFFF43F5E), // Rose
    Color(0xFF8B5CF6), // Violet
    Color(0xFF0EA5E9), // Sky
    Color(0xFF64748B)  // Slate (Other / Loose files)
)

private data class PieSlice(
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
            val stroke = Stroke(width = w * 0.14f, cap = StrokeCap.Round)
            drawArc(
                color = Color.White,
                startAngle = -90f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(w * 0.08f, h * 0.08f),
                size = Size(w * 0.84f, h * 0.84f),
                style = stroke
            )
            drawArc(
                color = Color(0xFFDCFA63),
                startAngle = 132f,
                sweepAngle = 126f,
                useCenter = false,
                topLeft = Offset(w * 0.08f, h * 0.08f),
                size = Size(w * 0.84f, h * 0.84f),
                style = stroke
            )
        }
        Text(
            text = "Analyzer",
            fontSize = 11.sp,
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

    val slices = remember(result) {
        if (result == null || result.totalBytes <= 0L) return@remember emptyList<PieSlice>()
        val top = result.folders.take(6).mapIndexed { i, f ->
            PieSlice(
                label = f.name,
                bytes = f.totalBytes,
                percent = f.percentOfVolume,
                color = PIE_PALETTE[i % (PIE_PALETTE.size - 1)],
                path = f.path
            )
        }
        val otherFoldersBytes = result.folders.drop(6).sumOf { it.totalBytes }
        val otherBytes = otherFoldersBytes + result.looseFilesBytes
        val out = top.toMutableList()
        if (otherBytes > 0L) {
            out.add(
                PieSlice(
                    label = if (otherFoldersBytes > 0L) "Other & Files" else "Files here",
                    bytes = otherBytes,
                    percent = (otherBytes.toFloat() / result.totalBytes.coerceAtLeast(1L)).coerceIn(0f, 1f),
                    color = PIE_PALETTE.last()
                )
            )
        }
        out
    }

    var selectedSliceIdx by remember(result) { mutableStateOf<Int?>(null) }
    var animTarget by remember(result) { mutableStateOf(0f) }
    LaunchedEffect(result) { animTarget = 1f }
    val sweepFactor by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing),
        label = "pie_sweep"
    )

    val isRust = result?.engineUsed?.startsWith("Rust") == true
    val selectedFiles = remember(selectedPaths) {
        selectedPaths.map { File(it) }.filter { it.exists() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canGoUp) {
                    Text(
                        text = "←",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(onClick = onNavigateUp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showVaultExtra) "Vault (Extra)"
                        else File(currentPath).name.ifBlank { volume?.label ?: "Storage Analyzer" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (showVaultExtra) "Private hidden storage • PIN protected"
                        else result?.engineUsed ?: "Scanning storage...",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (showVaultExtra) Color(0xFF7C3AED)
                        else if (isRust) Color(0xFF10B981) else Color(0xFFF59E0B)
                    )
                }
                if (!showVaultExtra && selectedPaths.isNotEmpty()) {
                    Text(
                        text = "${selectedPaths.size} sel",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Module Tabs: Storage Analyzer | Vault (Extra)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(4.dp),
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
                                fontSize = 11.sp,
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
                // Internal Storage / SD Card Switcher
                val showVolumes = if (volumes.isNotEmpty()) volumes else listOfNotNull(volume)
                if (showVolumes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        showVolumes.forEach { vol ->
                            val isSelected = volume?.rootPath == vol.rootPath
                            val isSd = vol.kind.name.contains("SD", ignoreCase = true) ||
                                vol.label.contains("SD", ignoreCase = true)
                            val title = if (isSd) "SD Card" else "Internal Storage"
                            val usedText = ToolboxEngine.formatBytesReadable(vol.usedBytes)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isSelected) Color(0xFF4F46E5) else Color.Transparent
                                    )
                                    .clickable(enabled = !isSelected) { onSelectVolume(vol) }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (isSd) "SD • $title" else title,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$usedText used",
                                        fontSize = 9.sp,
                                        color = if (isSelected) Color.White.copy(alpha = 0.85f)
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
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Not inserted",
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                if (loading) {
                    Spacer(Modifier.height(24.dp))
                    CircularProgressIndicator(strokeWidth = 3.dp)
                    Text("Analyzing with Rust engine...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(24.dp))
                } else if (result == null) {
                    Text("Unable to read this folder.", style = MaterialTheme.typography.bodySmall)
                } else {
                    // Animated Modern Canvas Donut / Pie Chart
                    val focused = selectedSliceIdx?.let { slices.getOrNull(it) }
                    if (result.totalBytes > 0L) {
                        Box(
                            modifier = Modifier.size(176.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(168.dp)) {
                                val strokeW = 24.dp.toPx()
                                val inset = strokeW / 2f
                                val arcSize = Size(size.width - strokeW, size.height - strokeW)
                                val topLeft = Offset(inset, inset)

                                drawArc(
                                    color = Color.Gray.copy(alpha = 0.14f),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeW)
                                )

                                var startAngle = -90f
                                val gap = if (slices.size > 1) 2.5f else 0f
                                slices.forEachIndexed { idx, slice ->
                                    val rawSweep = (slice.percent * 360f * sweepFactor)
                                    val sweep = (rawSweep - gap).coerceAtLeast(1.5f)
                                    val isSel = selectedSliceIdx == idx
                                    drawArc(
                                        color = if (selectedSliceIdx == null || isSel) slice.color else slice.color.copy(alpha = 0.35f),
                                        startAngle = startAngle,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(
                                            width = if (isSel) strokeW + 6.dp.toPx() else strokeW,
                                            cap = StrokeCap.Butt
                                        )
                                    )
                                    startAngle += rawSweep
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = focused?.label ?: "Total Used",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ToolboxEngine.formatBytesReadable(focused?.bytes ?: result.totalBytes),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = focused?.color ?: MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (focused != null) {
                                        String.format(Locale.US, "%.1f%%", focused.percent * 100f)
                                    } else {
                                        "${result.folders.size} dir · ${result.looseFiles.size} file"
                                    },
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Modern Canvas API stacked proportional bar for all subfolders inside
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Gray.copy(alpha = 0.14f))
                        ) {
                            var x = 0f
                            val h = size.height
                            slices.forEach { slice ->
                                val w = (size.width * slice.percent * sweepFactor).coerceAtLeast(2f)
                                drawRoundRect(
                                    color = slice.color,
                                    topLeft = Offset(x, 0f),
                                    size = Size(w.coerceAtMost(size.width - x), h),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                                x += w
                            }
                        }
                    }

                    // Tabular Action Grid: Cut | Copy | Move | Paste | Delete
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        val hasSel = selectedFiles.isNotEmpty()
                        Row(modifier = Modifier.fillMaxWidth()) {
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
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            AnalyzerTableCell(
                                label = if (hasClipboard) "Paste (${clipboardSummary?.take(8) ?: "clip"})" else "Paste",
                                color = Color(0xFF10B981),
                                enabled = hasClipboard,
                                modifier = Modifier.weight(1f)
                            ) {
                                onPasteHere()
                            }
                            AnalyzerTableDivider()
                            AnalyzerTableCell(
                                label = if (hasSel) "Delete (${selectedFiles.size})" else "Delete",
                                color = Color(0xFFEF4444),
                                enabled = hasSel,
                                modifier = Modifier.weight(1f)
                            ) {
                                onDeleteSelected(selectedFiles)
                                selectedPaths = emptySet()
                            }
                        }
                    }

                    // Subfolders section (with Canvas progress bars + checkboxes + drill-down)
                    if (result.folders.isNotEmpty()) {
                        Text(
                            text = "Folders (${result.folders.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                        )
                        result.folders.forEachIndexed { idx, folder ->
                            val barColor = PIE_PALETTE[idx % PIE_PALETTE.size]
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
                                        if (isChecked) barColor else Color.Transparent,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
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
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "📁 ${folder.name}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = ToolboxEngine.formatBytesReadable(folder.totalBytes),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = barColor
                                        )
                                    }
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                    ) {
                                        drawRoundRect(
                                            color = barColor.copy(alpha = 0.18f),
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
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "›",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = barColor,
                                    modifier = Modifier
                                        .clickable { onDrillDown(folder.path) }
                                        .padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }

                    // Individual Files Inside This Folder (Fixes missing files bug!)
                    if (result.looseFiles.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Files in this folder (${result.looseFiles.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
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
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnalyzerCheckBox(isChecked, MaterialTheme.colorScheme.primary) {
                                    toggleSelect(fileItem.path)
                                }
                                Text("📄", fontSize = 13.sp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fileItem.name,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ToolboxEngine.formatBytesReadable(fileItem.sizeBytes),
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (result.folders.isEmpty() && result.looseFiles.isEmpty()) {
                        Text(
                            text = "This folder is empty.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
                }
            }
        },
        confirmButton = {
            if (!showVaultExtra) {
                OutlinedButton(enabled = !loading, onClick = onRescan) {
                    Text("Rescan")
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun AnalyzerCheckBox(
    checked: Boolean,
    tint: Color,
    onToggle: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (checked) tint else Color.Transparent)
            .border(
                1.5.dp,
                if (checked) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Text("✓", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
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
            .padding(vertical = 9.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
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
            .height(32.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}
