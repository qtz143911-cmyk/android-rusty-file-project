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

val SkyAccent = Color(0xFF38BDF8)
val SkyDeep = Color(0xFF0284C7)
val RustOrange = Color(0xFFE05A2B)
val RustAmber = Color(0xFFFF9248)
val AppCardRadius = 20.dp

/**
 * Dual-tone signature gradient blending Sky Blue and Rust Orange/Amber across the app.
 */
fun dualToneGradient(darkTheme: Boolean): Brush {
    return if (darkTheme) {
        Brush.linearGradient(listOf(SkyDeep, SkyAccent, RustAmber))
    } else {
        Brush.linearGradient(listOf(SkyDeep, Color(0xFF0EA5E9), RustOrange))
    }
}

data class FolderColorOption(val id: String, val label: String, val color: Color)

val FolderColorOptions = listOf(
    FolderColorOption("sky", "Sky Blue", Color(0xFF38BDF8)),
    FolderColorOption("rust", "Rust Orange", Color(0xFFFF9248)),
    FolderColorOption("emerald", "Emerald", Color(0xFF4ADE80)),
    FolderColorOption("purple", "Purple", Color(0xFFC084FC)),
    FolderColorOption("rose", "Rose Pink", Color(0xFFFB7185)),
    FolderColorOption("amber", "Amber Gold", Color(0xFFFBBF24)),
    FolderColorOption("teal", "Teal", Color(0xFF2DD4BF)),
    FolderColorOption("indigo", "Indigo", Color(0xFF818CF8)),
)

fun folderColorById(id: String?): Color {
    return FolderColorOptions.find { it.id == id }?.color ?: SkyAccent
}

private val DarkColors = darkColorScheme(
    primary = SkyAccent,
    onPrimary = Color(0xFF061B29),
    primaryContainer = Color(0xFF0D334A),
    onPrimaryContainer = Color(0xFFC9ECFF),
    secondary = RustAmber,
    onSecondary = Color(0xFF2B1000),
    secondaryContainer = Color(0xFF4A220D),
    onSecondaryContainer = Color(0xFFFFDBC7),
    tertiary = Color(0xFF2DD4BF),
    background = Color(0xFF0E1117),
    onBackground = Color(0xFFF1F0EE),
    surface = Color(0xFF141923),
    onSurface = Color(0xFFF1F0EE),
    surfaceVariant = Color(0xFF1D2330),
    onSurfaceVariant = Color(0xFFA7B0C0),
    surfaceContainerLowest = Color(0xFF0A0D12),
    surfaceContainerLow = Color(0xFF131822),
    surfaceContainer = Color(0xFF181E2A),
    surfaceContainerHigh = Color(0xFF1F2736),
    surfaceContainerHighest = Color(0xFF273144),
    outline = Color(0xFF39445A),
    outlineVariant = Color(0xFF242D3E),
)

private val LightColors = lightColorScheme(
    primary = SkyDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F0FF),
    onPrimaryContainer = Color(0xFF032033),
    secondary = RustOrange,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5D6),
    onSecondaryContainer = Color(0xFF3B1200),
    tertiary = Color(0xFF0D9488),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF161A22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF161A22),
    surfaceVariant = Color(0xFFEAF0F7),
    onSurfaceVariant = Color(0xFF525D6F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = Color(0xFFF0F4F9),
    surfaceContainerHigh = Color(0xFFE6ECF4),
    surfaceContainerHighest = Color(0xFFDCE4EF),
    outline = Color(0xFFC1CBD8),
    outlineVariant = Color(0xFFDBE3EE),
)

private val AppTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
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
