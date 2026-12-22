package com.rustyfiles.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val SkyAccent = Color(0xFF0EA5E9)
val SkyDeep = Color(0xFF0369A1)
val RustOrange = Color(0xFFDC2626)
val RustAmber = Color(0xFFD97706)
val AppCardRadius = 18.dp

/**
 * Single vibrant accent brush (replaces previous dual-tone blue/orange gradient).
 */
fun dualToneGradient(darkTheme: Boolean): Brush {
    val c = if (darkTheme) Color(0xFF0284C7) else Color(0xFF0369A1)
    return Brush.horizontalGradient(listOf(c, c.copy(alpha = 0.72f)))
}

data class FolderColorOption(val id: String, val label: String, val color: Color)

/**
 * 8 single vibrant rich/dark color options for folder icons and accents.
 */
val FolderColorOptions = listOf(
    FolderColorOption("blue", "Electric Blue", Color(0xFF0284C7)),
    FolderColorOption("sapphire", "Deep Sapphire", Color(0xFF1D4ED8)),
    FolderColorOption("emerald", "Emerald", Color(0xFF059669)),
    FolderColorOption("teal", "Deep Teal", Color(0xFF0F766E)),
    FolderColorOption("violet", "Royal Violet", Color(0xFF6D28D9)),
    FolderColorOption("crimson", "Crimson", Color(0xFFBE123C)),
    FolderColorOption("magenta", "Vivid Magenta", Color(0xFFA21CAF)),
    FolderColorOption("amber", "Burnt Amber", Color(0xFFB45309)),
)

fun folderColorById(id: String?): Color {
    return when (id) {
        "sky" -> Color(0xFF0284C7)
        "rust" -> Color(0xFFBE123C)
        "purple" -> Color(0xFF6D28D9)
        "rose" -> Color(0xFFBE123C)
        "indigo" -> Color(0xFF1D4ED8)
        else -> FolderColorOptions.find { it.id == id }?.color ?: Color(0xFF0284C7)
    }
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFF0EA5E9),
    onPrimary = Color(0xFF041A29),
    primaryContainer = Color(0xFF0C3552),
    onPrimaryContainer = Color(0xFFCDEEFF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF041A29),
    secondaryContainer = Color(0xFF142A3E),
    onSecondaryContainer = Color(0xFFCDEEFF),
    tertiary = Color(0xFF059669),
    background = Color(0xFF090C12),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0F141D),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF18202E),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF07090E),
    surfaceContainerLow = Color(0xFF10151F),
    surfaceContainer = Color(0xFF151C28),
    surfaceContainerHigh = Color(0xFF1B2433),
    surfaceContainerHighest = Color(0xFF232E41),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0369A1),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F0FF),
    onPrimaryContainer = Color(0xFF032033),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF032033),
    tertiary = Color(0xFF059669),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8EEF5),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFD5DCE6),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
)

private val AppTypography = Typography(
    titleLarge = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun RustyFilesTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
