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
    volumes: List<StorageVolumeInfo> = emptyList(),
    scanSummary: CategoryScanSummary,
    onOpenSettings: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenVolume: (StorageVolumeInfo) -> Unit = { onOpenStorage() },
    onOpenFolder: (String) -> Unit,
    onOpenCategory: (MediaCategory) -> Unit,
    onOpenClean: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenToolbox: () -> Unit,
    onOpenNearbyShare: () -> Unit,
    onOpenScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rootPath = primaryVolume?.rootPath ?: "/storage/emulated/0"
    val limeAccent = Color(0xFFDCFA63)
    val textDark = Color(0xFF142B16)
    val internalVol = volumes.firstOrNull { it.kind == com.rustyfiles.android.storage.VolumeKind.INTERNAL }
        ?: primaryVolume
    val externalVol = volumes.firstOrNull { it.kind != com.rustyfiles.android.storage.VolumeKind.INTERNAL }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Side-by-side 50-50 Internal + External Storage cards with Used & Remaining
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomeStorageSplitCard(
                    badge = "INTERNAL",
                    volume = internalVol,
                    isInternal = true,
                    bgColor = Color(0xFF1A3D1C),
                    circleColor = Color(0xFF28582B),
                    trackColor = Color(0xFF112713),
                    accentColor = limeAccent,
                    labelColor = Color(0xFFC5E88D),
                    mutedColor = Color(0xFF9EC09F),
                    onClick = {
                        if (internalVol != null) onOpenVolume(internalVol) else onOpenStorage()
                    },
                    modifier = Modifier.weight(1f)
                )

                if (externalVol != null) {
                    val extBadge = if (externalVol.kind == com.rustyfiles.android.storage.VolumeKind.SD_CARD) {
                        "SD CARD"
                    } else {
                        "EXTERNAL"
                    }
                    HomeStorageSplitCard(
                        badge = extBadge,
                        volume = externalVol,
                        isInternal = false,
                        bgColor = Color(0xFF0F3544),
                        circleColor = Color(0xFF164E63),
                        trackColor = Color(0xFF0A242E),
                        accentColor = Color(0xFF38BDF8),
                        labelColor = Color(0xFF7DD3FC),
                        mutedColor = Color(0xFF93C5D6),
                        onClick = { onOpenVolume(externalVol) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    // Placeholder card so External / SD Card slot is always visible on Home
                    HomeStorageSplitCard(
                        badge = "SD CARD",
                        volume = null,
                        isInternal = false,
                        bgColor = MaterialTheme.colorScheme.surfaceContainer,
                        circleColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        accentColor = Color(0xFF64748B),
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        mutedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        onClick = onOpenStorage,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Full-width bright lime pill CTA button with lightning bolt icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(limeAccent)
                    .clickable { onOpenClean() },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(modifier = Modifier.size(15.dp)) {
                    val w = size.width
                    val h = size.height
                    val bolt = Path().apply {
                        moveTo(w * 0.58f, h * 0.08f)
                        lineTo(w * 0.16f, h * 0.56f)
                        lineTo(w * 0.48f, h * 0.56f)
                        lineTo(w * 0.40f, h * 0.92f)
                        lineTo(w * 0.84f, h * 0.42f)
                        lineTo(w * 0.52f, h * 0.42f)
                        close()
                    }
                    drawPath(
                        path = bolt,
                        color = textDark,
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                Spacer(Modifier.size(7.dp))
                Text(
                    text = "Free up space",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = textDark
                )
            }
        }

        // Categories (compact 3-column expressive pastel shaped cards)
        Text(
            text = "Categories",
            fontSize = 18.sp,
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

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        val homeTools = listOf(
            HomeToolShortcut("Clean up", Color(0xFF7CE0CE), "CLEAN", onOpenClean),
            HomeToolShortcut("Vault", Color(0xFFC4B5FD), "VAULT", onOpenVault),
            HomeToolShortcut("Toolbox", Color(0xFFF9A8B8), "TOOLBOX", onOpenToolbox),
            HomeToolShortcut("Nearby", Color(0xFF7DD3FC), "NEARBY", onOpenNearbyShare),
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

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun HomeStorageSplitCard(
    badge: String,
    volume: StorageVolumeInfo?,
    isInternal: Boolean,
    bgColor: Color,
    circleColor: Color,
    trackColor: Color,
    accentColor: Color,
    labelColor: Color,
    mutedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = volume?.totalBytes ?: 0L
    val used = volume?.usedBytes ?: 0L
    val free = volume?.freeBytes ?: 0L
    val targetRatio = if (total > 0L) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedRatio by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = tween(durationMillis = 700),
        label = "home_split_storage_${badge}"
    )
    val usedPct = (targetRatio * 100f).toInt()
    val hasVolume = volume != null && total > 0L
    val titleColor = if (hasVolume) Color.White else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = circleColor,
                radius = size.height * 0.58f,
                center = Offset(size.width * 0.90f, size.height * 0.08f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = badge,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    color = labelColor,
                    maxLines = 1
                )
                if (hasVolume) {
                    Text(
                        text = "$usedPct%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }

            if (hasVolume) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = formatCompactGb(used),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleColor,
                        maxLines = 1
                    )
                    Text(
                        text = "Used • of ${formatWholeGb(total)}",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = mutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Remaining / Free clearly highlighted
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(trackColor.copy(alpha = 0.65f))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Free",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = mutedColor
                    )
                    Text(
                        text = formatCompactGb(free),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        maxLines = 1
                    )
                }

                // Compact pill progress bar
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                ) {
                    val h = size.height
                    val w = size.width
                    val radius = CornerRadius(h / 2f, h / 2f)
                    drawRoundRect(color = trackColor, size = size, cornerRadius = radius)
                    val fillW = (w * animatedRatio.coerceIn(0f, 1f)).coerceAtLeast(if (used > 0L) h else 0f)
                    if (fillW > 0f) {
                        drawRoundRect(color = accentColor, size = Size(fillW, h), cornerRadius = radius)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Not inserted",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = titleColor.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                    Text(
                        text = if (isInternal) "No storage detected" else "Insert external SD",
                        fontSize = 9.5.sp,
                        color = mutedColor,
                        maxLines = 1
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(trackColor.copy(alpha = 0.65f))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Free", fontSize = 9.sp, color = mutedColor)
                    Text("—", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = mutedColor)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(trackColor)
                )
            }
        }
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
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(40.dp),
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
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (countText != null) {
            Text(
                text = countText,
                fontSize = 9.5.sp,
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
                    .border(1.3.dp, tint, RoundedCornerShape(3.dp))
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            ) {
                Text("PDF", fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, color = tint)
            }
        }
        "AUDIO" -> Text("♪", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = tint)
        "DOWNLOADS" -> Text("↓", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = tint)
        else -> {
            Canvas(modifier = Modifier.size(16.dp)) {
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
