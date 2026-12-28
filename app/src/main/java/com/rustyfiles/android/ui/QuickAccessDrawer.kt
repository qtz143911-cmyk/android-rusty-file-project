package com.rustyfiles.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.android.storage.StorageVolumeInfo
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class QuickAccessDestination(val label: String) {
    ALL_FILES("All Files"),
    RECENT_FILES("Recent Files"),
    STARRED_FILES("Starred Files"),
    DOWNLOADS("Downloads")
}

data class QuickAccessFileEntry(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val sizeBytes: Long,
    val modifiedMs: Long
)

/**
 * Compact top-left Quick Access bar featuring the three-line menu trigger
 * and rounded-square purple-indigo AS logo badge matching the user's screenshot.
 */
@Composable
fun QuickAccessTopBar(
    title: String = "AS File Explorer",
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color(0xFFF8FAFC),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Three horizontal lines hamburger button
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenDrawer),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val w = size.width
                    val h = size.height
                    val stroke = 2.5.dp.toPx()
                    val color = Color(0xFF334155)
                    listOf(0.22f, 0.50f, 0.78f).forEach { yFrac ->
                        drawLine(
                            color = color,
                            start = Offset(w * 0.08f, h * yFrac),
                            end = Offset(w * 0.92f, h * yFrac),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Rounded-square purple-indigo AS brand badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(11.dp),
                        ambientColor = Color(0xFF6366F1).copy(alpha = 0.40f),
                        spotColor = Color(0xFF7C3AED).copy(alpha = 0.45f)
                    )
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF6366F1), Color(0xFF7C3AED))
                        )
                    )
                    .clickable(onClick = onOpenDrawer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "AS",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = (-0.4).sp
                )
            }

            Text(
                text = title,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Sliding Quick Access side drawer matching the reference image:
 * QUICK ACCESS header, All Files, Recent Files, Starred Files, Downloads,
 * and a pinned live Internal Storage progress card at the bottom.
 */
@Composable
fun QuickAccessSideDrawer(
    visible: Boolean,
    activeDestination: QuickAccessDestination,
    internalVolume: StorageVolumeInfo?,
    onSelect: (QuickAccessDestination) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Dim scrim behind drawer
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.38f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onDismiss
                    )
            )
        }

        // Slide-in white Quick Access panel
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(
                animationSpec = tween(260, easing = FastOutSlowInEasing),
                initialOffsetX = { -it }
            ) + fadeIn(tween(180)),
            exit = slideOutHorizontally(
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                targetOffsetX = { -it }
            ) + fadeOut(tween(150))
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.75f),
                shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp),
                color = Color(0xFFFFFFFF),
                shadowElevation = 18.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "QUICK ACCESS",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp,
                            color = Color(0xFF64748B),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )

                        QuickAccessDestination.entries.forEach { dest ->
                            val selected = activeDestination == dest
                            val fgColor = if (selected) Color(0xFF4F46E5) else Color(0xFF334155)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) Color(0xFFEEF2FF) else Color.Transparent)
                                    .clickable { onSelect(dest) }
                                    .padding(horizontal = 12.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                QuickAccessGlyph(destination = dest, tint = fgColor)
                                Text(
                                    text = dest.label,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = fgColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    HorizontalDivider(color = Color(0xFFE2E8F0))

                    // Bottom Internal Storage live card
                    val total = internalVolume?.totalBytes ?: 0L
                    val used = internalVolume?.usedBytes ?: 0L
                    val ratio = if (total > 0L) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                    val pct = (ratio * 100f).toInt()
                    val usedGb = formatGbOneDecimal(used)
                    val totalGb = formatGbWhole(total)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFF8FAFC))
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp))
                            .clickable { onSelect(QuickAccessDestination.ALL_FILES) }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Internal Storage",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E293B)
                            )
                            Text(
                                text = if (total > 0L) "$pct%" else "—",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF4F46E5)
                            )
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        ) {
                            val r = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = Color(0xFFE2E8F0),
                                size = size,
                                cornerRadius = r
                            )
                            if (ratio > 0f) {
                                val fillW = (size.width * ratio).coerceAtLeast(size.height)
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF6366F1), Color(0xFFA855F7))
                                    ),
                                    size = Size(fillW.coerceAtMost(size.width), size.height),
                                    cornerRadius = r
                                )
                            }
                        }

                        Text(
                            text = if (total > 0L) "$usedGb used of $totalGb" else "Storage unavailable",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean dedicated list screen for Recent Files and Starred Files launched from the Quick Access panel.
 */
@Composable
fun QuickAccessFilesScreen(
    destination: QuickAccessDestination,
    items: List<QuickAccessFileEntry>,
    loading: Boolean,
    onBack: () -> Unit,
    onOpenItem: (QuickAccessFileEntry) -> Unit,
    onToggleStar: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFE6F3FF), Color(0xFFF3F8FF), Color(0xFFE0EFFD))
                )
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color(0xFFCBD5E1), CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Text("←", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = destination.label,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A)
                )
                Text(
                    text = if (loading) "Scanning files..." else "${items.size} item(s)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF475569)
                )
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 3.dp, color = Color(0xFF4F46E5))
            }
        } else if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (destination == QuickAccessDestination.STARRED_FILES) {
                        "No starred files yet. Open any file or folder details to pin/star it."
                    } else {
                        "No recent files found."
                    },
                    fontSize = 13.sp,
                    color = Color(0xFF475569),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(items, key = { it.path }) { entry ->
                    val ext = if (entry.isDir) "" else entry.name.substringAfterLast('.', "")
                    val parentName = remember(entry.path) { File(entry.path).parentFile?.name.orEmpty() }
                    val sizeText = if (entry.isDir) "Folder" else formatGbOrMb(entry.sizeBytes)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(14.dp))
                            .clickable { onOpenItem(entry) }
                            .padding(horizontal = 11.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FileBadgeIcon(isDir = entry.isDir, ext = ext, size = 34.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(sizeText)
                                    if (parentName.isNotBlank()) append(" · $parentName")
                                    if (entry.modifiedMs > 0L) append(" · ${dateFmt.format(Date(entry.modifiedMs))}")
                                },
                                fontSize = 10.5.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onToggleStar != null && destination == QuickAccessDestination.STARRED_FILES) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFEF3C7))
                                    .clickable { onToggleStar(entry.path) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("★", fontSize = 16.sp, color = Color(0xFFD97706))
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(140.dp)) }
            }
        }
    }
}

@Composable
private fun QuickAccessGlyph(destination: QuickAccessDestination, tint: Color) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (destination) {
            QuickAccessDestination.ALL_FILES -> {
                val house = Path().apply {
                    moveTo(w * 0.14f, h * 0.44f)
                    lineTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.86f, h * 0.44f)
                    lineTo(w * 0.86f, h * 0.86f)
                    lineTo(w * 0.14f, h * 0.86f)
                    close()
                }
                drawPath(house, color = tint, style = s)
            }
            QuickAccessDestination.RECENT_FILES -> {
                drawCircle(color = tint, radius = w * 0.40f, center = Offset(w / 2f, h / 2f), style = s)
                drawLine(tint, Offset(w * 0.50f, h * 0.28f), Offset(w * 0.50f, h * 0.52f), strokeWidth = s.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.67f, h * 0.62f), strokeWidth = s.width, cap = StrokeCap.Round)
            }
            QuickAccessDestination.STARRED_FILES -> {
                val cx = w / 2f
                val cy = h / 2f
                val outerR = w * 0.42f
                val innerR = w * 0.18f
                val star = Path()
                for (i in 0 until 10) {
                    val ang = (-90.0 + i * 36.0) * (Math.PI / 180.0)
                    val r = if (i % 2 == 0) outerR else innerR
                    val x = cx + (Math.cos(ang) * r).toFloat()
                    val y = cy + (Math.sin(ang) * r).toFloat()
                    if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                }
                star.close()
                drawPath(star, color = tint, style = s)
            }
            QuickAccessDestination.DOWNLOADS -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.64f), strokeWidth = s.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.30f, h * 0.46f), Offset(w * 0.50f, h * 0.66f), strokeWidth = s.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.70f, h * 0.46f), Offset(w * 0.50f, h * 0.66f), strokeWidth = s.width, cap = StrokeCap.Round)
                val tray = Path().apply {
                    moveTo(w * 0.16f, h * 0.68f)
                    lineTo(w * 0.16f, h * 0.84f)
                    lineTo(w * 0.84f, h * 0.84f)
                    lineTo(w * 0.84f, h * 0.68f)
                }
                drawPath(tray, color = tint, style = s)
            }
        }
    }
}

private fun formatGbOneDecimal(bytes: Long): String {
    if (bytes <= 0L) return "0.0 GB"
    return String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

private fun formatGbWhole(bytes: Long): String {
    if (bytes <= 0L) return "0 GB"
    return String.format(Locale.US, "%.0f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

private fun formatGbOrMb(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    val gb = safe / (1024.0 * 1024.0 * 1024.0)
    if (gb >= 1.0) return String.format(Locale.US, "%.2f GB", gb)
    val mb = safe / (1024.0 * 1024.0)
    if (mb >= 1.0) return String.format(Locale.US, "%.1f MB", mb)
    val kb = safe / 1024.0
    return if (kb >= 1.0) String.format(Locale.US, "%.0f KB", kb) else "$safe B"
}
