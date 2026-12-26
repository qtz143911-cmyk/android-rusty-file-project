package com.rustyfiles.android.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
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
                elevation = 12.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = Color(0xFF6366F1).copy(alpha = 0.35f),
                spotColor = Color(0xFF06B6D4).copy(alpha = 0.40f)
            )
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF4F46E5), Color(0xFF0891B2))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round)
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
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
    }
}

/**
 * Modern Compose Canvas API Storage Analyzer dialog powered by the native Rust engine.
 */
@Composable
fun StorageAnalyzerPieDialog(
    volume: StorageVolumeInfo?,
    currentPath: String,
    result: DirectoryAnalysis?,
    loading: Boolean,
    onDrillDown: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onDismiss: () -> Unit
) {
    val rootPath = volume?.rootPath ?: currentPath
    val canGoUp = currentPath.isNotBlank() && currentPath != rootPath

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
                    label = if (otherFoldersBytes > 0L) "Other & Files" else "Loose files",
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
    LaunchedEffect(result) {
        animTarget = 1f
    }
    val sweepFactor by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "pie_sweep"
    )

    val isRust = result?.engineUsed?.startsWith("Rust") == true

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
                        text = File(currentPath).name.ifBlank { volume?.label ?: "Storage Analyzer" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = result?.engineUsed ?: "Scanning storage...",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isRust) Color(0xFF10B981) else Color(0xFFF59E0B)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (loading) {
                    Spacer(Modifier.height(24.dp))
                    CircularProgressIndicator(strokeWidth = 3.dp)
                    Text("Analyzing with Rust engine...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(24.dp))
                } else if (result == null || result.totalBytes == 0L) {
                    Text("No files found in this folder.", style = MaterialTheme.typography.bodySmall)
                } else {
                    // Animated Modern Canvas Donut / Pie Chart
                    val focused = selectedSliceIdx?.let { slices.getOrNull(it) }
                    Box(
                        modifier = Modifier.size(196.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(186.dp)) {
                            val strokeW = 28.dp.toPx()
                            val inset = strokeW / 2f
                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                            val topLeft = Offset(inset, inset)

                            // Track ring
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
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ToolboxEngine.formatBytesReadable(focused?.bytes ?: result.totalBytes),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = focused?.color ?: MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (focused != null) {
                                    String.format(Locale.US, "%.1f%%", focused.percent * 100f)
                                } else {
                                    "${result.totalFiles} files"
                                },
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Legend Chips (Tap to highlight slice)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        slices.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pair.forEach { slice ->
                                    val idx = slices.indexOf(slice)
                                    val active = selectedSliceIdx == idx
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (active) slice.color.copy(alpha = 0.16f)
                                                else MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                            .border(
                                                1.dp,
                                                if (active) slice.color else Color.Transparent,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                selectedSliceIdx = if (active) null else idx
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(slice.color)
                                        )
                                        Text(
                                            text = slice.label,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.0f%%", slice.percent * 100f),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = slice.color
                                        )
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Ranked Folder Breakdown (Tap to drill down)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        result.folders.take(15).forEachIndexed { idx, folder ->
                            val barColor = PIE_PALETTE[idx % PIE_PALETTE.size]
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .clickable { onDrillDown(folder.path) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = folder.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = ToolboxEngine.formatBytesReadable(folder.totalBytes),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = barColor
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(barColor.copy(alpha = 0.16f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(folder.percentOfVolume.coerceIn(0.02f, 1f))
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(barColor)
                                    )
                                }
                                Text(
                                    text = "${folder.fileCount} files · ${folder.folderCount} subfolders · ${String.format(Locale.US, "%.1f%%", folder.percentOfVolume * 100f)} · Tap to open ›",
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
