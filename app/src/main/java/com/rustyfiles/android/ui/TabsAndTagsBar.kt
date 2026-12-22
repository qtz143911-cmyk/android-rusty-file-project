package com.rustyfiles.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.android.storage.FileColorTag
import java.io.File

data class BrowserTab(
    val id: String,
    val path: String
) {
    val title: String
        get() {
            val normalized = path.trimEnd('/')
            if (normalized.isEmpty() || normalized == "/storage/emulated/0" || normalized == "/sdcard") {
                return "Internal"
            }
            val name = File(normalized).name
            return if (name.isBlank() || name == "0") "Internal" else name
        }
}

/**
 * Slim horizontal folder tab strip optimized for mobile screens.
 */
@Composable
fun FolderTabBar(
    tabs: List<BrowserTab>,
    activeTabId: String,
    onSelectTab: (BrowserTab) -> Unit,
    onCloseTab: (BrowserTab) -> Unit,
    onAddTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val selected = tab.id == activeTabId
            val shape = RoundedCornerShape(9.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surfaceContainerLow
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) SkyAccent.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.outlineVariant,
                        shape = shape
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tab.title,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) SkyAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tabs.size > 1) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "×",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { onCloseTab(tab) }
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(23.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable { onAddTab() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = SkyAccent
            )
        }
    }
}

/**
 * Compact mobile feature strip: Ferry, Downloads, Recycle Bin, and a collapsible Tags filter toggle.
 */
@Composable
fun MobileFeatureStrip(
    activeTagFilter: FileColorTag?,
    trashCount: Int,
    ferryOn: Boolean,
    downloadCount: Int,
    onOpenFerry: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onSelectTagFilter: (FileColorTag?) -> Unit,
    modifier: Modifier = Modifier
) {
    var tagsExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FeaturePill(
            label = if (ferryOn) "Ferry •" else "Ferry",
            accent = if (ferryOn) Color(0xFF4ADE80) else RustAmber,
            selected = ferryOn,
            onClick = onOpenFerry
        )
        FeaturePill(
            label = if (downloadCount > 0) "Downloads ($downloadCount)" else "Downloads",
            accent = SkyAccent,
            selected = downloadCount > 0,
            onClick = onOpenDownloads
        )
        FeaturePill(
            label = if (trashCount > 0) "Bin ($trashCount)" else "Bin",
            accent = Color(0xFFF87171),
            selected = false,
            onClick = onOpenRecycleBin
        )
        FeaturePill(
            label = when {
                activeTagFilter != null -> "Tag: ${activeTagFilter.label} ×"
                tagsExpanded -> "Tags ▴"
                else -> "Tags ▾"
            },
            accent = activeTagFilter?.color ?: MaterialTheme.colorScheme.onSurfaceVariant,
            selected = activeTagFilter != null || tagsExpanded,
            onClick = {
                if (activeTagFilter != null && !tagsExpanded) {
                    onSelectTagFilter(null)
                } else {
                    tagsExpanded = !tagsExpanded
                }
            }
        )
        if (tagsExpanded) {
            FileColorTag.entries.forEach { tag ->
                val selected = activeTagFilter == tag
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) tag.color.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surfaceContainerLow
                        )
                        .border(
                            1.dp,
                            if (selected) tag.color else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(50)
                        )
                        .clickable { onSelectTagFilter(if (selected) null else tag) }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(tag.color)
                    )
                    Text(
                        text = tag.label,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) tag.color else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturePill(
    label: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) accent.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(
                1.dp,
                if (selected) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 3.5.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
        )
    }
}
