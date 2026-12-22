package com.rustyfiles.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class FileCategory(val badgeBg: Color, val tint: Color, val label: String) {
    FOLDER(Color(0x2838BDF8), Color(0xFF38BDF8), "DIR"),
    IMAGE(Color(0x2A60A5FA), Color(0xFF60A5FA), "IMG"),
    VIDEO(Color(0x2AA855F7), Color(0xFFC084FC), "VID"),
    AUDIO(Color(0x2A22C55E), Color(0xFF4ADE80), "AUD"),
    ARCHIVE(Color(0x2AF59E0B), Color(0xFFFBBF24), "ZIP"),
    PDF(Color(0x2AEF4444), Color(0xFFF87171), "PDF"),
    CODE(Color(0x2A14B8A6), Color(0xFF2DD4BF), "CODE"),
    APK(Color(0x2A84CC16), Color(0xFFA3E635), "APK"),
    DOC(Color(0x2A818CF8), Color(0xFFA5B4FC), "DOC"),
    OTHER(Color(0x2694A3B8), Color(0xFF94A3B8), "FILE")
}

fun categorizeFile(isDir: Boolean, ext: String): FileCategory {
    if (isDir) return FileCategory.FOLDER
    return when (ext.lowercase()) {
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "jxl", "svg" -> FileCategory.IMAGE
        "mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp" -> FileCategory.VIDEO
        "mp3", "flac", "wav", "ogg", "opus", "m4a", "aac" -> FileCategory.AUDIO
        "zip", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "rar", "iso", "udf" -> FileCategory.ARCHIVE
        "pdf" -> FileCategory.PDF
        "apk", "apks", "xapk" -> FileCategory.APK
        "kt", "java", "rs", "py", "js", "ts", "json", "toml", "yaml", "yml", "xml", "html", "css", "sh", "c", "cpp", "h" -> FileCategory.CODE
        "txt", "md", "doc", "docx", "odt", "rtf", "csv", "xls", "xlsx", "ppt", "pptx" -> FileCategory.DOC
        else -> FileCategory.OTHER
    }
}

@Composable
fun FileBadgeIcon(
    isDir: Boolean,
    ext: String,
    size: Dp = 48.dp,
    folderTint: Color = SkyAccent,
    modifier: Modifier = Modifier
) {
    val category = categorizeFile(isDir, ext)
    val activeTint = if (isDir) folderTint else category.tint
    val activeBg = if (isDir) folderTint.copy(alpha = 0.22f) else category.badgeBg
    val shortExt = when {
        isDir -> ""
        ext.isNotEmpty() -> ext.uppercase().take(4)
        else -> category.label
    }
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(activeBg.copy(alpha = 0.34f), activeBg.copy(alpha = 0.14f))
                )
            )
            .border(width = 1.dp, color = activeTint.copy(alpha = 0.32f), shape = shape),
        contentAlignment = Alignment.Center
    ) {
        if (isDir) {
            FolderGlyph(tint = activeTint, size = size * 0.62f)
        } else {
            Text(
                text = shortExt,
                color = activeTint,
                fontSize = if (shortExt.length >= 4) 9.5.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp
            )
        }
    }
}

/**
 * Translucent glass layered folder icon matching the reference design:
 * curved top-left tab, two tilted white paper sheets peeking inside, and a frosted
 * front pocket shaded using monochrome light/dark tones of the single vibrant color.
 */
@Composable
fun FolderGlyph(
    tint: Color,
    size: Dp = 26.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Monochrome tonal shades derived from the single vibrant folder color
        val brightTop = Color(
            red = (tint.red + 0.34f).coerceAtMost(1f),
            green = (tint.green + 0.34f).coerceAtMost(1f),
            blue = (tint.blue + 0.34f).coerceAtMost(1f),
            alpha = 0.88f
        )
        val deepBase = Color(
            red = (tint.red * 0.62f).coerceIn(0f, 1f),
            green = (tint.green * 0.62f).coerceIn(0f, 1f),
            blue = (tint.blue * 0.72f).coerceIn(0f, 1f),
            alpha = 0.96f
        )
        val tabTop = Color(
            red = (tint.red + 0.28f).coerceAtMost(1f),
            green = (tint.green + 0.28f).coerceAtMost(1f),
            blue = (tint.blue + 0.28f).coerceAtMost(1f),
            alpha = 0.95f
        )

        // 1. Rounded back folder shell with smooth curved top-left tab
        val backPath = Path().apply {
            val r = w * 0.14f
            moveTo(w * 0.08f, h * 0.22f)
            quadraticTo(w * 0.08f, h * 0.08f, w * 0.22f, h * 0.08f)
            lineTo(w * 0.38f, h * 0.08f)
            cubicTo(w * 0.45f, h * 0.08f, w * 0.47f, h * 0.16f, w * 0.54f, h * 0.16f)
            lineTo(w * 0.78f, h * 0.16f)
            quadraticTo(w * 0.92f, h * 0.16f, w * 0.92f, h * 0.30f)
            lineTo(w * 0.92f, h * 0.80f)
            quadraticTo(w * 0.92f, h * 0.94f, w * 0.92f - r, h * 0.94f)
            lineTo(w * 0.08f + r, h * 0.94f)
            quadraticTo(w * 0.08f, h * 0.94f, w * 0.08f, h * 0.80f)
            close()
        }
        drawPath(
            path = backPath,
            brush = Brush.verticalGradient(
                colors = listOf(tabTop, deepBase),
                startY = h * 0.08f,
                endY = h * 0.94f
            )
        )

        // 2. Back tilted white document sheet (tilted slightly clockwise)
        val sheet1 = Path().apply {
            moveTo(w * 0.20f, h * 0.18f)
            lineTo(w * 0.82f, h * 0.23f)
            quadraticTo(w * 0.86f, h * 0.235f, w * 0.86f, h * 0.29f)
            lineTo(w * 0.80f, h * 0.83f)
            quadraticTo(w * 0.79f, h * 0.87f, w * 0.74f, h * 0.86f)
            lineTo(w * 0.14f, h * 0.78f)
            quadraticTo(w * 0.11f, h * 0.77f, w * 0.12f, h * 0.72f)
            lineTo(w * 0.16f, h * 0.22f)
            quadraticTo(w * 0.165f, h * 0.18f, w * 0.20f, h * 0.18f)
            close()
        }
        drawPath(
            path = sheet1,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFFFF).copy(alpha = 0.88f), Color(0xFFE2E8F0).copy(alpha = 0.72f)),
                startY = h * 0.18f,
                endY = h * 0.84f
            )
        )

        // 3. Front tilted white document sheet (tilted slightly counter-clockwise)
        val sheet2 = Path().apply {
            moveTo(w * 0.16f, h * 0.25f)
            lineTo(w * 0.76f, h * 0.21f)
            quadraticTo(w * 0.80f, h * 0.21f, w * 0.81f, h * 0.26f)
            lineTo(w * 0.84f, h * 0.78f)
            quadraticTo(w * 0.84f, h * 0.83f, w * 0.79f, h * 0.84f)
            lineTo(w * 0.22f, h * 0.87f)
            quadraticTo(w * 0.18f, h * 0.87f, w * 0.17f, h * 0.82f)
            lineTo(w * 0.14f, h * 0.30f)
            quadraticTo(w * 0.14f, h * 0.26f, w * 0.16f, h * 0.25f)
            close()
        }
        drawPath(
            path = sheet2,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFFFF).copy(alpha = 0.94f), Color(0xFFDBEAFE).copy(alpha = 0.80f)),
                startY = h * 0.21f,
                endY = h * 0.87f
            )
        )

        // 4. Translucent frosted glass front pocket
        val pocketCorner = CornerRadius(w * 0.14f, w * 0.14f)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    brightTop.copy(alpha = 0.74f),
                    tint.copy(alpha = 0.80f),
                    deepBase.copy(alpha = 0.92f)
                ),
                startY = h * 0.30f,
                endY = h * 0.94f
            ),
            topLeft = Offset(w * 0.08f, h * 0.30f),
            size = Size(w * 0.84f, h * 0.64f),
            cornerRadius = pocketCorner
        )

        // 5. Crisp translucent glass rim highlight stroke
        drawRoundRect(
            color = Color.White.copy(alpha = 0.34f),
            topLeft = Offset(w * 0.08f, h * 0.30f),
            size = Size(w * 0.84f, h * 0.64f),
            cornerRadius = pocketCorner,
            style = Stroke(width = (w * 0.022f).coerceAtLeast(1f))
        )
    }
}

@Composable
fun SearchGlyph(tint: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(width = this.size.minDimension * 0.13f)
        val r = this.size.minDimension * 0.30f
        val center = Offset(this.size.width * 0.42f, this.size.height * 0.42f)
        drawCircle(color = tint, radius = r, center = center, style = stroke)
        drawLine(
            color = tint,
            start = Offset(center.x + r * 0.72f, center.y + r * 0.72f),
            end = Offset(this.size.width * 0.88f, this.size.height * 0.88f),
            strokeWidth = stroke.width
        )
    }
}
