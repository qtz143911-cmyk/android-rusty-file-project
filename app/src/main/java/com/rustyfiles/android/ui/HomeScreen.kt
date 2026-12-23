package com.rustyfiles.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.rustyfiles.android.storage.CategoryScanSummary
import com.rustyfiles.android.storage.MediaCategory
import com.rustyfiles.android.storage.StorageVolumeInfo
import java.util.Calendar
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    primaryVolume: StorageVolumeInfo?,
    scanSummary: CategoryScanSummary,
    onOpenSettings: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenCategory: (MediaCategory) -> Unit,
    onOpenClean: () -> Unit,
    modifier: Modifier = Modifier
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    var showLargeBanner by remember { mutableStateOf(true) }

    val total = primaryVolume?.totalBytes ?: 0L
    val used = primaryVolume?.usedBytes ?: 0L
    val free = primaryVolume?.freeBytes ?: 0L
    val targetRatio = if (total > 0L) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedRatio by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = tween(durationMillis = 700),
        label = "home_storage_arc"
    )
    val usedPct = (targetRatio * 100f).toInt()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header: Greeting + "Your files" + Settings gear icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Your files",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenSettings() },
                contentAlignment = Alignment.Center
            ) {
                Text("⚙", fontSize = 23.sp, color = MaterialTheme.colorScheme.onSurface)
            }
        }

        // Pill Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable { onSearchClick() }
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SearchGlyph(tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
            Text(
                text = "Search files",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Internal Storage Ring Card (larger DPI & Purple-to-Blue accent)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF1D1836).copy(alpha = if (MaterialTheme.colorScheme.background == Color.White || MaterialTheme.colorScheme.background == Color(0xFFF5F6FA)) 0.08f else 0.92f))
                .border(1.5.dp, Color(0xFF7C3AED).copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .clickable { onOpenStorage() }
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            val purpleAccent = Color(0xFF7C3AED)
            val blueAccent = Color(0xFF2563EB)
            Box(
                modifier = Modifier.size(142.dp),
                contentAlignment = Alignment.Center
            ) {
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 15.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(purpleAccent, blueAccent, Color(0xFF8B5CF6), purpleAccent)
                        ),
                        startAngle = -90f,
                        sweepAngle = 360f * animatedRatio,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$usedPct%",
                        fontSize = 29.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "used",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = primaryVolume?.label ?: "Internal storage",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = formatCompactGb(free),
                    fontSize = 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF7C3AED)
                )
                Text(
                    text = "free",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${formatCompactGb(used)} of ${formatCompactGb(total)} used",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Dismissible Large Files insight banner
        AnimatedVisibility(visible = showLargeBanner && scanSummary.largeFilesCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF3A2840))
                    .border(1.dp, Color(0xFF563E60), RoundedCornerShape(18.dp))
                    .clickable { onOpenClean() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("💡", fontSize = 18.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Large files",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${scanSummary.largeFilesCount} files over 100 MB are using ${formatCompactGb(scanSummary.largeFilesBytes)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFDCD3E2)
                    )
                }
                Text(
                    text = "✕",
                    fontSize = 17.sp,
                    color = Color(0xFFDCD3E2),
                    modifier = Modifier
                        .clickable { showLargeBanner = false }
                        .padding(4.dp)
                )
            }
        }

        // Categories 2-column grid
        Text(
            text = "Categories",
            style = MaterialTheme.typography.titleMedium,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        val displayCats = listOf(
            MediaCategory.IMAGES,
            MediaCategory.VIDEOS,
            MediaCategory.AUDIO,
            MediaCategory.DOCUMENTS,
            MediaCategory.APKS,
            MediaCategory.ARCHIVES
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            displayCats.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { cat ->
                        val stat = scanSummary.stats[cat]
                        CategoryCard(
                            category = cat,
                            count = stat?.count ?: 0L,
                            bytes = stat?.bytes ?: 0L,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenCategory(cat) }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun CategoryCard(
    category: MediaCategory,
    count: Long,
    bytes: Long,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val iconGlyph = when (category) {
        MediaCategory.IMAGES -> "🖼"
        MediaCategory.VIDEOS -> "▶"
        MediaCategory.AUDIO -> "♪"
        MediaCategory.DOCUMENTS -> "📄"
        MediaCategory.APKS -> "📦"
        MediaCategory.ARCHIVES -> "🗜"
        MediaCategory.OTHERS -> "📁"
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(category.color.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Text(iconGlyph, fontSize = 19.sp, color = category.color)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = category.label,
                style = MaterialTheme.typography.titleMedium,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$count · ${formatCompactGb(bytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun formatCompactGb(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    if (gb >= 1.0) return String.format(Locale.US, "%.1f GB", gb)
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
}
