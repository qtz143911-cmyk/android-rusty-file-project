package com.rustyfiles.android.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.rustyfiles.android.utils.RefreshRateHelper

@Composable
fun FullSettingsScreen(
    themeMode: AppThemeMode,
    materialYou: Boolean,
    accentColorId: String,
    gridColumns: Int,
    folderIconSizeDp: Float,
    fontScale: Float,
    gridViewDefault: Boolean,
    refreshRateHz: Int = RefreshRateHelper.RATE_AUTO,
    appliedRefreshRateHz: Float = 0f,
    supportedRefreshRates: List<Int> = emptyList(),
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleMaterialYou: (Boolean) -> Unit,
    onSelectAccentColor: (String) -> Unit,
    onChangeGridColumns: (Int) -> Unit,
    onChangeFolderSize: (Float) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onToggleGridViewDefault: (Boolean) -> Unit,
    onSelectRefreshRate: (Int) -> Unit = {},
    onOpenNearbyShare: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeAccent = folderColorById(accentColorId)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top header: Back arrow + "Settings"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Text("←", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "Settings",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // APPEARANCE section label
        Text(
            text = "APPEARANCE",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.primary
        )

        // Segmented Theme Bar: System | Light | Dark | AMOLED
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(50))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
        ) {
            AppThemeMode.entries.forEachIndexed { idx, mode ->
                val selected = mode == themeMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                            else Color.Transparent
                        )
                        .clickable { onSelectThemeMode(mode) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (idx < AppThemeMode.entries.lastIndex) {
                    Box(
                        modifier = Modifier
                            .size(width = 1.dp, height = 44.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                }
            }
        }

        // Material You colors toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("🎨", fontSize = 19.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text("Material You colors", style = MaterialTheme.typography.titleMedium, fontSize = 15.sp)
                Text(
                    "Use your wallpaper colors when available",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = materialYou, onCheckedChange = onToggleMaterialYou)
        }

        // Accent color swatches (8 circular vibrant colors with checkmark)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("🖌", fontSize = 19.sp, modifier = Modifier.padding(top = 4.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Accent color", style = MaterialTheme.typography.titleMedium, fontSize = 15.sp)
                FolderColorOptions.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { opt ->
                            val selected = accentColorId == opt.id
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(opt.color)
                                    .border(
                                        width = if (selected) 2.5.dp else 0.dp,
                                        color = if (selected) Color.White else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectAccentColor(opt.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Text("✓", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Grid density slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("⊞", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Grid density: $gridColumns columns",
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 15.sp
                )
                Slider(
                    value = gridColumns.toFloat(),
                    onValueChange = { onChangeGridColumns(it.toInt().coerceIn(3, 6)) },
                    valueRange = 3f..6f,
                    steps = 2,
                    colors = SliderDefaults.colors(
                        thumbColor = activeAccent,
                        activeTrackColor = activeAccent
                    )
                )
            }
        }

        // Folder Size Ruler slider with live translucent glass folder preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                FolderGlyph(tint = activeAccent, size = (folderIconSizeDp * 0.50f).coerceIn(32f, 50f).dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Folder size: ${folderIconSizeDp.toInt()} dp",
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 15.sp
                )
                Slider(
                    value = folderIconSizeDp.coerceIn(72f, 100f),
                    onValueChange = { onChangeFolderSize(it.coerceIn(72f, 100f)) },
                    valueRange = 72f..100f,
                    steps = 27,
                    colors = SliderDefaults.colors(
                        thumbColor = activeAccent,
                        activeTrackColor = activeAccent
                    )
                )
            }
        }

        // Font size slider + live preview card
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("TT", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Font size: ${(fontScale * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 15.sp
                )
                Slider(
                    value = fontScale,
                    onValueChange = onChangeFontScale,
                    valueRange = 0.85f..1.25f,
                    steps = 7,
                    colors = SliderDefaults.colors(
                        thumbColor = activeAccent,
                        activeTrackColor = activeAccent
                    )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "The quick brown fox jumps over the lazy dog.",
                        fontSize = (14f * fontScale).sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Display Refresh Rate selector (Auto | 60 Hz | 90 Hz | 120 Hz)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("⚡", fontSize = 19.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Display refresh rate",
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Choose 60 Hz, 90 Hz, or 120 Hz for smoother animations",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
            ) {
                RefreshRateHelper.ALL_OPTIONS.forEachIndexed { idx, hz ->
                    val selected = refreshRateHz == hz
                    val label = if (hz == RefreshRateHelper.RATE_AUTO) "Auto" else "$hz Hz"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .background(
                                if (selected) activeAccent.copy(alpha = 0.28f)
                                else Color.Transparent
                            )
                            .clickable { onSelectRefreshRate(hz) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (idx < RefreshRateHelper.ALL_OPTIONS.lastIndex) {
                        Box(
                            modifier = Modifier
                                .size(width = 1.dp, height = 44.dp)
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }
                }
            }
            Text(
                text = RefreshRateHelper.formatStatusText(
                    targetHz = refreshRateHz,
                    appliedHz = appliedRefreshRateHz,
                    supportedRates = supportedRefreshRates
                ),
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // BROWSING section
        Text(
            text = "BROWSING",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.primary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("▦", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Grid view by default",
                style = MaterialTheme.typography.titleMedium,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = gridViewDefault, onCheckedChange = onToggleGridViewDefault)
        }

        // Nearby Share / Quick Share entry
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable { onOpenNearbyShare() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Nearby Share • Quick Share", style = MaterialTheme.typography.titleMedium, fontSize = 15.sp)
                Text(
                    "Send & receive files using Android's original Quick Share",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.primary)
        }

        // Developer Information Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DEVELOPER INFORMATION",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Ver 11.2",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = "ALOK KUMAR",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "CURRENT POSITION",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.46f)
                    )
                    Text(
                        text = ":  ASSISTANT TEACHER",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(0.54f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "PLACE",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.46f)
                    )
                    Text(
                        text = ":  UTTAR PRADESH",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(0.54f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "EMAIL",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.46f)
                    )
                    Text(
                        text = ":  qty14911@gmail.com",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(0.54f)
                            .clickable {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:qty14911@gmail.com")))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "qty14911@gmail.com", Toast.LENGTH_SHORT).show()
                                }
                            }
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AS FILE EXPLORER",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "©2026 Alok dev agency.",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
