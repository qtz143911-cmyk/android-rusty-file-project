package com.rustyfiles.android.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.android.storage.CategoryScanSummary
import com.rustyfiles.android.storage.MediaCategory
import com.rustyfiles.android.storage.StorageVolumeInfo
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class HomeToolShortcut(
    val label: String,
    val bgColor: Color,
    val iconKey: String,
    val onClick: () -> Unit
)

@Composable
fun HomeDashboardScreen(
    primaryVolume: StorageVolumeInfo?,
    scanSummary: CategoryScanSummary,
    onOpenSettings: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenCategory: (MediaCategory) -> Unit,
    onOpenClean: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenToolbox: () -> Unit,
    onOpenFerry: () -> Unit,
    onOpenScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rootPath = primaryVolume?.rootPath ?: "/storage/emulated/0"
    val total = primaryVolume?.totalBytes ?: 0L
    val used = primaryVolume?.usedBytes ?: 0L
    val free = primaryVolume?.freeBytes ?: 0L
    val targetRatio = if (total > 0L) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedRatio by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = tween(durationMillis = 700),
        label = "home_wavy_storage"
    )
    val usedPct = (targetRatio * 100f).toInt()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Expressive Sage Green Storage Card with Wavy/Scalloped Progress Ring
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF90C689))
                .clickable { onOpenStorage() }
        ) {
            // Subtle organic background corner accent
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color(0xFF9FD196).copy(alpha = 0.55f),
                    radius = size.height * 0.62f,
                    center = Offset(size.width * 0.94f, size.height * 0.14f)
                )
                drawCircle(
                    color = Color(0xFF83B97C).copy(alpha = 0.45f),
                    radius = size.height * 0.48f,
                    center = Offset(size.width * 0.08f, size.height * 0.96f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Wavy circular gauge
                Box(
                    modifier = Modifier.size(126.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 7.5.dp.toPx()
                        val radius = (size.minDimension / 2f) - strokePx - 4.dp.toPx()
                        val cx = size.width / 2f
                        val cy = size.height / 2f

                        // Muted dark sage background circle track
                        drawCircle(
                            color = Color(0xFF5A7E56),
                            radius = radius,
                            center = Offset(cx, cy),
                            style = Stroke(width = strokePx)
                        )

                        // Wavy lime-yellow progress arc
                        val sweepDeg = 360f * animatedRatio
                        if (sweepDeg > 2f) {
                            val wavePath = Path()
                            val steps = 120
                            val amp = 3.2.dp.toPx()
                            val waves = 18f
                            for (i in 0..steps) {
                                val t = i.toFloat() / steps
                                val angleDeg = -90f + sweepDeg * t
                                val rad = angleDeg * (PI / 180.0)
                                val rWave = radius + sin(angleDeg * waves * (PI / 180.0)).toFloat() * amp
                                val x = cx + cos(rad).toFloat() * rWave
                                val y = cy + sin(rad).toFloat() * rWave
                                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                            }
                            drawPath(
                                path = wavePath,
                                color = Color(0xFFDFEE6A),
                                style = Stroke(
                                    width = strokePx + 1.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatWholeGb(free),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF142112)
                        )
                        Text(
                            text = "free",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1F331C)
                        )
                    }
                }

                // Right column info + "Free up space" pill button
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = primaryVolume?.label ?: "Internal storage",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF162614)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatCompactGb(used),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF101D0F)
                    )
                    Text(
                        text = "of ${formatWholeGb(total)} · $usedPct% used",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1D301A)
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFDFEE6A))
                            .clickable { onOpenClean() }
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Free up space",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF18240E),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Categories (3-column expressive pastel shaped cards)
        Text(
            text = "Categories",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        val categoryOrder = listOf(
            MediaCategory.IMAGES,
            MediaCategory.VIDEOS,
            MediaCategory.AUDIO,
            MediaCategory.DOCUMENTS,
            MediaCategory.PDFS,
            MediaCategory.ARCHIVES,
            MediaCategory.APKS
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val tiles: List<@Composable (Modifier) -> Unit> = buildList {
                categoryOrder.forEach { cat ->
                    val count = scanSummary.stats[cat]?.count ?: 0L
                    add { mod ->
                        ExpressiveCategoryTile(
                            title = cat.label,
                            countText = count.toString(),
                            bgColor = cat.color,
                            shapeKind = cat.name,
                            iconKey = cat.name,
                            modifier = mod,
                            onClick = { onOpenCategory(cat) }
                        )
                    }
                }
                add { mod ->
                    ExpressiveCategoryTile(
                        title = "Downloads",
                        countText = null,
                        bgColor = Color(0xFFF9BA90),
                        shapeKind = "CIRCLE",
                        iconKey = "DOWNLOADS",
                        modifier = mod,
                        onClick = {
                            val dl = File(rootPath, "Download")
                            onOpenFolder(if (dl.exists()) dl.absolutePath else rootPath)
                        }
                    )
                }
            }

            tiles.chunked(3).forEach { rowTiles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowTiles.forEach { tile ->
                        tile(Modifier.weight(1f))
                    }
                    repeat(3 - rowTiles.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Tools (4-column circular pastel icon buttons)
        Text(
            text = "Tools",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        val homeTools = listOf(
            HomeToolShortcut("Clean up", Color(0xFF7CE0CE), "CLEAN", onOpenClean),
            HomeToolShortcut("Vault", Color(0xFFC4B5FD), "VAULT", onOpenVault),
            HomeToolShortcut("Toolbox", Color(0xFFF9A8B8), "TOOLBOX", onOpenToolbox),
            HomeToolShortcut("Nearby", Color(0xFFCBE658), "NEARBY", onOpenFerry),
            HomeToolShortcut("Browse", Color(0xFF93C5FD), "BROWSE", onOpenStorage),
            HomeToolShortcut("Scan", Color(0xFFFCD36D), "SCAN", onOpenScanner),
            HomeToolShortcut("Settings", Color(0xFFFCA58A), "SETTINGS", onOpenSettings),
            HomeToolShortcut("Search", Color(0xFFF9BA90), "SEARCH", onSearchClick)
        )

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            homeTools.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { item.onClick() }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(item.bgColor),
                                contentAlignment = Alignment.Center
                            ) {
                                HomeToolGlyph(key = item.iconKey, tint = Color(0xFF14181F))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Quick access section
        Text(
            text = "Quick access",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        val quickFolders = listOf("Download", "Pictures", "DCIM", "Music", "Documents", "Movies")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickFolders.forEach { folderName ->
                val target = File(rootPath, folderName)
                if (target.exists() && target.isDirectory) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { onOpenFolder(target.absolutePath) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FolderGlyph(tint = MaterialTheme.colorScheme.primary, size = 18.dp)
                        Text(
                            text = folderName,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ExpressiveCategoryTile(
    title: String,
    countText: String?,
    bgColor: Color,
    shapeKind: String,
    iconKey: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.size(54.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension / 2f
                when (shapeKind) {
                    "IMAGES", "APKS", "ARCHIVES" -> {
                        val lobes = if (shapeKind == "ARCHIVES") 7 else 8
                        val p = Path()
                        for (i in 0..72) {
                            val ang = i * (2.0 * PI / 72.0)
                            val rr = r * (0.86f + 0.12f * cos(lobes * ang).toFloat())
                            val x = cx + cos(ang).toFloat() * rr
                            val y = cy + sin(ang).toFloat() * rr
                            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                        }
                        p.close()
                        drawPath(p, color = bgColor)
                    }
                    "VIDEOS" -> {
                        val cr = r * 0.48f
                        val off = r * 0.34f
                        drawCircle(bgColor, radius = cr, center = Offset(cx - off, cy - off))
                        drawCircle(bgColor, radius = cr, center = Offset(cx + off, cy - off))
                        drawCircle(bgColor, radius = cr, center = Offset(cx - off, cy + off))
                        drawCircle(bgColor, radius = cr, center = Offset(cx + off, cy + off))
                    }
                    "AUDIO" -> {
                        val p = Path()
                        for (i in 0..72) {
                            val ang = i * (2.0 * PI / 72.0)
                            val rr = r * (0.78f + 0.21f * cos(8.0 * ang).toFloat())
                            val x = cx + cos(ang).toFloat() * rr
                            val y = cy + sin(ang).toFloat() * rr
                            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                        }
                        p.close()
                        drawPath(p, color = bgColor)
                    }
                    "DOCUMENTS" -> {
                        drawRoundRect(
                            color = bgColor,
                            topLeft = Offset(size.width * 0.08f, size.height * 0.08f),
                            size = Size(size.width * 0.84f, size.height * 0.84f),
                            cornerRadius = CornerRadius(r * 0.8f, r * 0.8f)
                        )
                    }
                    "PDFS" -> {
                        val p = Path()
                        for (i in 0 until 6) {
                            val ang = (i * 60.0 - 90.0) * (PI / 180.0)
                            val x = cx + cos(ang).toFloat() * (r * 0.94f)
                            val y = cy + sin(ang).toFloat() * (r * 0.94f)
                            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                        }
                        p.close()
                        drawPath(p, color = bgColor)
                    }
                    else -> {
                        drawCircle(bgColor, radius = r * 0.92f, center = Offset(cx, cy))
                    }
                }
            }
            CategoryTileGlyph(key = iconKey, tint = Color(0xFF1A1E24))
        }

        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (countText != null) {
            Text(
                text = countText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryTileGlyph(key: String, tint: Color) {
    when (key) {
        "PDFS" -> {
            Box(
                modifier = Modifier
                    .border(1.5.dp, tint, RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text("PDF", fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, color = tint)
            }
        }
        "AUDIO" -> Text("♪", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = tint)
        "DOWNLOADS" -> Text("↓", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = tint)
        else -> {
            Canvas(modifier = Modifier.size(20.dp)) {
                val w = size.width
                val h = size.height
                val s = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                when (key) {
                    "IMAGES" -> {
                        drawRoundRect(tint, Offset(w * 0.1f, h * 0.15f), Size(w * 0.8f, h * 0.7f), CornerRadius(3f, 3f), style = s)
                        val m = Path().apply {
                            moveTo(w * 0.16f, h * 0.72f)
                            lineTo(w * 0.42f, h * 0.46f)
                            lineTo(w * 0.62f, h * 0.66f)
                            lineTo(w * 0.74f, h * 0.54f)
                            lineTo(w * 0.86f, h * 0.72f)
                        }
                        drawPath(m, tint, style = s)
                    }
                    "VIDEOS" -> {
                        drawRoundRect(tint, Offset(w * 0.1f, h * 0.2f), Size(w * 0.8f, h * 0.65f), CornerRadius(3f, 3f), style = s)
                        drawLine(tint, Offset(w * 0.1f, h * 0.42f), Offset(w * 0.9f, h * 0.42f), strokeWidth = s.width)
                        drawLine(tint, Offset(w * 0.35f, h * 0.2f), Offset(w * 0.28f, h * 0.42f), strokeWidth = s.width)
                        drawLine(tint, Offset(w * 0.65f, h * 0.2f), Offset(w * 0.58f, h * 0.42f), strokeWidth = s.width)
                    }
                    "DOCUMENTS" -> {
                        drawRoundRect(tint, Offset(w * 0.2f, h * 0.12f), Size(w * 0.6f, h * 0.76f), CornerRadius(3f, 3f), style = s)
                        drawLine(tint, Offset(w * 0.34f, h * 0.38f), Offset(w * 0.66f, h * 0.38f), strokeWidth = s.width)
                        drawLine(tint, Offset(w * 0.34f, h * 0.56f), Offset(w * 0.66f, h * 0.56f), strokeWidth = s.width)
                        drawLine(tint, Offset(w * 0.34f, h * 0.72f), Offset(w * 0.54f, h * 0.72f), strokeWidth = s.width)
                    }
                    "ARCHIVES" -> {
                        val p = Path().apply {
                            moveTo(w * 0.1f, h * 0.22f)
                            lineTo(w * 0.42f, h * 0.22f)
                            lineTo(w * 0.52f, h * 0.34f)
                            lineTo(w * 0.9f, h * 0.34f)
                            lineTo(w * 0.9f, h * 0.80f)
                            lineTo(w * 0.1f, h * 0.80f)
                            close()
                        }
                        drawPath(p, tint, style = s)
                        drawLine(tint, Offset(w * 0.42f, h * 0.46f), Offset(w * 0.42f, h * 0.70f), strokeWidth = s.width)
                    }
                    "APKS" -> {
                        drawArc(tint, 180f, 180f, false, Offset(w * 0.22f, h * 0.28f), Size(w * 0.56f, h * 0.56f), style = s)
                        drawLine(tint, Offset(w * 0.22f, h * 0.58f), Offset(w * 0.78f, h * 0.58f), strokeWidth = s.width)
                        drawLine(tint, Offset(w * 0.34f, h * 0.32f), Offset(w * 0.24f, h * 0.18f), strokeWidth = s.width)
                        drawLine(tint, Offset(w * 0.66f, h * 0.32f), Offset(w * 0.76f, h * 0.18f), strokeWidth = s.width)
                        drawCircle(tint, 1.5.dp.toPx(), Offset(w * 0.40f, h * 0.46f))
                        drawCircle(tint, 1.5.dp.toPx(), Offset(w * 0.60f, h * 0.46f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeToolGlyph(key: String, tint: Color) {
    val label = when (key) {
        "CLEAN" -> "🧹"
        "VAULT" -> "🔒"
        "TOOLBOX" -> "🧰"
        "NEARBY" -> "((•))"
        "BROWSE" -> "🗂"
        "SCAN" -> "⊞"
        "SETTINGS" -> "⚙"
        "SEARCH" -> "🔍"
        else -> "•"
    }
    Text(
        text = label,
        fontSize = if (key == "NEARBY") 13.sp else 20.sp,
        fontWeight = FontWeight.ExtraBold,
        color = tint
    )
}

internal fun formatCompactGb(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    if (gb >= 1.0) return String.format(Locale.US, "%.1f GB", gb)
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
}

private fun formatWholeGb(bytes: Long): String {
    if (bytes <= 0L) return "0 GB"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 10.0) String.format(Locale.US, "%.0f GB", gb)
    else String.format(Locale.US, "%.1f GB", gb)
}
