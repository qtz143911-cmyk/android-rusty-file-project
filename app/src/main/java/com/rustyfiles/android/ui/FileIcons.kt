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
 * Upgraded dual-tone layered folder icon with soft top highlight & inner tab depth.
 */
@Composable
fun FolderGlyph(
    tint: Color,
    size: Dp = 26.dp,
    secondaryTint: Color = RustAmber,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Dual-tone back flap transitioning from primary tint into complementary accent
        val backPath = Path().apply {
            moveTo(w * 0.06f, h * 0.20f)
            lineTo(w * 0.40f, h * 0.20f)
            lineTo(w * 0.50f, h * 0.32f)
            lineTo(w * 0.94f, h * 0.32f)
            lineTo(w * 0.94f, h * 0.84f)
            lineTo(w * 0.06f, h * 0.84f)
            close()
        }
        drawPath(
            path = backPath,
            brush = Brush.linearGradient(
                colors = listOf(secondaryTint.copy(alpha = 0.85f), tint.copy(alpha = 0.72f))
            )
        )

        // Subtle inner highlight slip
        drawRoundRect(
            color = Color.White.copy(alpha = 0.78f),
            topLeft = Offset(w * 0.14f, h * 0.36f),
            size = Size(w * 0.72f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )

        // Dual-tone front rounded body blending tint -> secondaryTint
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(tint.copy(alpha = 1f), secondaryTint.copy(alpha = 0.88f)),
                start = Offset(0f, h * 0.40f),
                end = Offset(w, h * 0.88f)
            ),
            topLeft = Offset(w * 0.04f, h * 0.40f),
            size = Size(w * 0.92f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )

        // Top glossy rim sheen
        drawLine(
            color = Color.White.copy(alpha = 0.46f),
            start = Offset(w * 0.14f, h * 0.45f),
            end = Offset(w * 0.86f, h * 0.45f),
            strokeWidth = h * 0.032f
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
