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
    val title: String get() = File(path).name.ifBlank { "Storage" }
}

/**
 * Compact horizontal folder tab strip modeled after RustyFiles desktop tabs for Android mobile.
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
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val selected = tab.id == activeTabId
            val shape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.surfaceContainerHighest
                        else MaterialTheme.colorScheme.surfaceContainerLow
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) SkyAccent.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.outlineVariant,
                        shape = shape
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tab.title,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) SkyAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tabs.size > 1) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "×",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { onCloseTab(tab) }
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable { onAddTab() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = SkyAccent
            )
        }
    }
}

/**
 * Horizontal mobile-friendly row for quick access to Pinned folders, Color Tags, Ferry, HyperDownload, and Recycle Bin.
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FeaturePill(
            label = if (ferryOn) "Ferry • On" else "Ferry",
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
            label = if (trashCount > 0) "Recycle Bin ($trashCount)" else "Recycle Bin",
            accent = Color(0xFFF87171),
            selected = false,
            onClick = onOpenRecycleBin
        )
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
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tag.color)
                )
                Text(
                    text = tag.label,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) tag.color else MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                if (selected) accent.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(
                1.dp,
                if (selected) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
        )
    }
}
