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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import com.rustyfiles.android.storage.CategoryScanSummary
import com.rustyfiles.android.storage.MediaCategory
import com.rustyfiles.android.storage.StorageVolumeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

    // Count items inside Download folder off the UI thread so the Downloads tile also shows real count
    var downloadCount by remember(rootPath) { mutableStateOf<Int?>(null) }
    LaunchedEffect(rootPath) {
        downloadCount = withContext(Dispatchers.IO) {
            val dl = File(rootPath, "Download")
            if (dl.exists() && dl.isDirectory) dl.listFiles()?.size ?: 0 else null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFDFF2FF), Color(0xFFEDF8FF), Color(0xFFD8EFFE))
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Side-by-side 50-50 Internal + External Storage cards with identical height
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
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
                    mutedColor = Color(0xFFCBE8CC),
                    onClick = {
                        if (internalVol != null) onOpenVolume(internalVol) else onOpenStorage()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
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
                        mutedColor = Color(0xFFB8DFEC),
                        onClick = { onOpenVolume(externalVol) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                } else {
                    // Placeholder card in soft sky-slate so External / SD Card slot matches the light theme & height
                    HomeStorageSplitCard(
                        badge = "SD CARD",
                        volume = null,
                        isInternal = false,
                        bgColor = Color(0xFFCCE7FA),
                        circleColor = Color(0xFFB8DDF7),
                        trackColor = Color(0xFFAED4F2),
                        accentColor = Color(0xFF0284C7),
                        labelColor = Color(0xFF0C4A6E),
                        mutedColor = Color(0xFF1E3A5F),
                        onClick = onOpenStorage,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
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
                Canvas(modifier = Modifier.size(16.dp)) {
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
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                Spacer(Modifier.size(7.dp))
                Text(
                    text = "Free up space",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textDark
                )
            }
        }

        // Categories (soft light pastel 3-column boxes with bold dark labels & file counts)
        Text(
            text = "Categories",
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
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

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            val tiles: List<@Composable (Modifier) -> Unit> = buildList {
                categoryOrder.forEach { cat ->
                    val count = scanSummary.stats[cat]?.count ?: 0L
                    val countLabel = if (count == 1L) "1 file" else "$count files"
                    val (cardBg, cardBorder, badgeBg) = homeCategoryPalette(cat.name)
                    add { mod ->
                        ExpressiveCategoryTile(
                            title = cat.label,
                            countText = countLabel,
                            bgColor = badgeBg,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            shapeKind = cat.name,
                            iconKey = cat.name,
                            modifier = mod,
                            onClick = { onOpenCategory(cat) }
                        )
                    }
                }
                val (dlBg, dlBorder, dlBadge) = homeCategoryPalette("DOWNLOADS")
                val dlCountLabel = when (val c = downloadCount) {
                    null -> "Open folder"
                    1 -> "1 item"
                    else -> "$c items"
                }
                add { mod ->
                    ExpressiveCategoryTile(
                        title = "Downloads",
                        countText = dlCountLabel,
                        bgColor = dlBadge,
                        cardBg = dlBg,
                        cardBorder = dlBorder,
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    rowTiles.forEach { tile ->
                        tile(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    repeat(3 - rowTiles.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(156.dp))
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
    val titleColor = if (hasVolume) Color.White else Color(0xFF0F172A)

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
                .fillMaxHeight()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = badge,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        color = labelColor,
                        maxLines = 1
                    )
                    if (hasVolume) {
                        Text(
                            text = "$usedPct%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                    }
                }

                if (hasVolume) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = formatCompactGb(used),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = titleColor,
                            maxLines = 1
                        )
                        Text(
                            text = "Used · of ${formatWholeGb(total)}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Not inserted",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = titleColor,
                            maxLines = 1
                        )
                        Text(
                            text = if (isInternal) "No storage detected" else "Insert external SD",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = mutedColor,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(trackColor.copy(alpha = 0.72f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Free",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = mutedColor
                    )
                    Text(
                        text = if (hasVolume) formatCompactGb(free) else "—",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        maxLines = 1
                    )
                }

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
                    if (hasVolume) {
                        val fillW = (w * animatedRatio.coerceIn(0f, 1f)).coerceAtLeast(if (used > 0L) h else 0f)
                        if (fillW > 0f) {
                            drawRoundRect(color = accentColor, size = Size(fillW, h), cornerRadius = radius)
                        }
                    }
                }
            }
        }
    }
}

private fun homeCategoryPalette(key: String): Triple<Color, Color, Color> = when (key) {
    "IMAGES" -> Triple(Color(0xFFFCE7F3), Color(0xFFF472B6), Color(0xFFF9A8D4))    // Soft Pink
    "VIDEOS" -> Triple(Color(0xFFFFEDD5), Color(0xFFFB923C), Color(0xFFFDBA74))    // Soft Peach
    "AUDIO" -> Triple(Color(0xFFEDE9FE), Color(0xFFA78BFA), Color(0xFFC4B5FD))     // Soft Lavender
    "DOCUMENTS" -> Triple(Color(0xFFDBEAFE), Color(0xFF60A5FA), Color(0xFF93C5FD)) // Soft Sky Blue
    "PDFS" -> Triple(Color(0xFFFFE4E6), Color(0xFFFB7185), Color(0xFFFDA4AF))      // Soft Coral
    "ARCHIVES" -> Triple(Color(0xFFFEF3C7), Color(0xFFF59E0B), Color(0xFFFCD34D))  // Soft Amber
    "APKS" -> Triple(Color(0xFFCCFBF1), Color(0xFF14B8A6), Color(0xFF5EEAD4))      // Soft Mint
    else -> Triple(Color(0xFFE0F2FE), Color(0xFF0EA5E9), Color(0xFF7DD3FC))        // Soft Aasmani (Downloads)
}

@Composable
private fun ExpressiveCategoryTile(
    title: String,
    countText: String,
    bgColor: Color,
    cardBg: Color,
    cardBorder: Color,
    shapeKind: String,
    iconKey: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .heightIn(min = 108.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(cardBg, Color.White.copy(alpha = 0.92f))
                )
            )
            .border(1.2.dp, cardBorder.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(42.dp),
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
            CategoryTileGlyph(key = iconKey, tint = Color(0xFF0F172A))
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.80f))
                .border(0.8.dp, cardBorder.copy(alpha = 0.55f), RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = countText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
