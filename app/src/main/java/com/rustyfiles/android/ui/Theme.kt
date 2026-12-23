package com.rustyfiles.android.ui

import androidx.compose.foundation.isSystemInDarkTheme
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

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    AMOLED("amoled", "AMOLED");

    companion object {
        fun fromId(id: String?): AppThemeMode = entries.find { it.id == id } ?: DARK
    }
}

val SkyAccent = Color(0xFF0EA5E9)
val SkyDeep = Color(0xFF0369A1)
val RustOrange = Color(0xFFDC2626)
val RustAmber = Color(0xFFD97706)
val AppCardRadius = 18.dp

/**
 * Accent brush derived from single vibrant accent color.
 */
fun dualToneGradient(darkTheme: Boolean): Brush {
    val c = if (darkTheme) Color(0xFF7C6CF6) else Color(0xFF5B4BDB)
    return Brush.horizontalGradient(listOf(c, Color(0xFF06B6D4)))
}

data class FolderColorOption(val id: String, val label: String, val color: Color)

/**
 * 8 vibrant accent color options matching the reference Settings screen.
 */
val FolderColorOptions = listOf(
    FolderColorOption("indigo", "Violet", Color(0xFF6366F1)),
    FolderColorOption("cyan", "Cyan", Color(0xFF06B6D4)),
    FolderColorOption("pink", "Pink", Color(0xFFEC4899)),
    FolderColorOption("emerald", "Emerald", Color(0xFF10B981)),
    FolderColorOption("amber", "Amber", Color(0xFFF59E0B)),
    FolderColorOption("coral", "Coral", Color(0xFFEF4444)),
    FolderColorOption("purple", "Purple", Color(0xFF8B5CF6)),
    FolderColorOption("blue", "Royal Blue", Color(0xFF3B82F6)),
)

fun folderColorById(id: String?): Color {
    return when (id) {
        "sky" -> Color(0xFF06B6D4)
        "sapphire" -> Color(0xFF3B82F6)
        "teal" -> Color(0xFF10B981)
        "violet" -> Color(0xFF8B5CF6)
        "crimson", "rust", "rose" -> Color(0xFFEF4444)
        "magenta" -> Color(0xFFEC4899)
        else -> FolderColorOptions.find { it.id == id }?.color ?: Color(0xFF6366F1)
    }
}

private fun buildDarkColors(accent: Color, amoled: Boolean) = darkColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.22f),
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = Color(0xFF06B6D4),
    onSecondary = Color(0xFF041A29),
    secondaryContainer = Color(0xFF1A2233),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFF10B981),
    background = if (amoled) Color(0xFF000000) else Color(0xFF0C0C14),
    onBackground = Color(0xFFF4F4F8),
    surface = if (amoled) Color(0xFF000000) else Color(0xFF11111B),
    onSurface = Color(0xFFF4F4F8),
    surfaceVariant = if (amoled) Color(0xFF111116) else Color(0xFF1B1B27),
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainerLowest = if (amoled) Color(0xFF000000) else Color(0xFF09090F),
    surfaceContainerLow = if (amoled) Color(0xFF0D0D12) else Color(0xFF151520),
    surfaceContainer = if (amoled) Color(0xFF121218) else Color(0xFF1A1A26),
    surfaceContainerHigh = if (amoled) Color(0xFF181820) else Color(0xFF21212F),
    surfaceContainerHighest = if (amoled) Color(0xFF20202A) else Color(0xFF292938),
    outline = Color(0xFF323244),
    outlineVariant = if (amoled) Color(0xFF1D1D26) else Color(0xFF232333),
)

private fun buildLightColors(accent: Color) = lightColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.16f),
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF032033),
    tertiary = Color(0xFF059669),
    background = Color(0xFFF5F6FA),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEBEDF3),
    onSurfaceVariant = Color(0xFF525866),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FAFC),
    surfaceContainer = Color(0xFFF1F3F8),
    surfaceContainerHigh = Color(0xFFE6E9F2),
    surfaceContainerHighest = Color(0xFFDADEEB),
    outline = Color(0xFFCBD2E1),
    outlineVariant = Color(0xFFE2E6F0),
)

private fun buildTypography(scale: Float): Typography {
    val s = scale.coerceIn(0.85f, 1.3f)
    return Typography(
        titleLarge = TextStyle(fontSize = (22f * s).sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleMedium = TextStyle(fontSize = (15.5f * s).sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = TextStyle(fontSize = (13.5f * s).sp, fontWeight = FontWeight.Normal),
        bodySmall = TextStyle(fontSize = (11.5f * s).sp, fontWeight = FontWeight.Normal),
        labelMedium = TextStyle(fontSize = (11.5f * s).sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = (10f * s).sp, fontWeight = FontWeight.Medium),
    )
}

@Composable
fun RustyFilesTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accentColor: Color = Color(0xFF6366F1),
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colors = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) buildDarkColors(accentColor, amoled = false) else buildLightColors(accentColor)
        AppThemeMode.LIGHT -> buildLightColors(accentColor)
        AppThemeMode.DARK -> buildDarkColors(accentColor, amoled = false)
        AppThemeMode.AMOLED -> buildDarkColors(accentColor, amoled = true)
    }
    MaterialTheme(
        colorScheme = colors,
        typography = buildTypography(fontScale),
        content = content
    )
}
