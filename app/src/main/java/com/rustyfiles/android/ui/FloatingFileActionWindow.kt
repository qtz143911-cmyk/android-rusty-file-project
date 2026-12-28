package com.rustyfiles.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Floating non-blocking Action Menu Window for file operations:
 * Cut, Copy, Move, Paste, Permanent Delete, and Share.
 * Automatically pops open whenever items are selected or queued on the clipboard,
 * while still allowing the user to browse into a destination folder to Paste.
 */
@Composable
fun FloatingFileActionWindow(
    visible: Boolean,
    selectedCount: Int,
    allCurrentSelected: Boolean,
    isMultiSelect: Boolean = true,
    clipboardSummary: String?,
    currentDestName: String,
    pasteEnabled: Boolean,
    onToggleMultiSelect: (Boolean) -> Unit = {},
    onToggleSelectAll: () -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onPaste: () -> Unit,
    onPermanentDelete: () -> Unit,
    onShare: () -> Unit,
    canMoveToVault: Boolean = true,
    onMoveToVault: () -> Unit = {},
    onClearClipboard: () -> Unit,
    onDoneSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    var minimized by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 } + scaleIn(initialScale = 0.94f),
        exit = fadeOut() + slideOutVertically { it / 2 } + scaleOut(targetScale = 0.94f),
        modifier = modifier
    ) {
        val hasSelection = selectedCount > 0
        val hasClipboard = !clipboardSummary.isNullOrBlank()
        val accentStart = if (hasClipboard && !hasSelection) Color(0xFF0284C7) else Color(0xFF4F46E5)
        val accentEnd = if (hasClipboard && !hasSelection) Color(0xFF0D9488) else Color(0xFF7C3AED)

        if (minimized) {
            // Compact floating pill when minimized
            Row(
                modifier = Modifier
                    .shadow(14.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(accentStart, accentEnd)))
                    .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(50))
                    .clickable { minimized = false }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = when {
                        hasSelection -> "$selectedCount sel • File Actions"
                        hasClipboard -> "Paste ready • $clipboardSummary"
                        else -> "File Actions"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("▲", fontSize = 10.sp, color = Color.White.copy(alpha = 0.9f))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(22.dp),
                        ambientColor = accentStart.copy(alpha = 0.32f),
                        spotColor = accentEnd.copy(alpha = 0.36f)
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.98f))
                    .border(1.2.dp, accentStart.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header bar with status, Single/Multi toggle, Select All, Minimize, Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(accentStart, accentEnd)))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                hasSelection -> if (isMultiSelect) "$selectedCount selected" else "1 selected (Single)"
                                hasClipboard -> clipboardSummary
                                else -> "File Actions"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasClipboard) {
                            Text(
                                text = "Paste target: $currentDestName",
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (hasSelection) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf(false to "Single", true to "Multi").forEach { (multi, label) ->
                                val active = isMultiSelect == multi
                                Text(
                                    text = label,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) accentStart else Color.Transparent)
                                        .clickable { onToggleMultiSelect(multi) }
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (isMultiSelect) {
                            Text(
                                text = if (allCurrentSelected) "None" else "All",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .clickable(onClick = onToggleSelectAll)
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { minimized = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("—", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable {
                                if (hasSelection) onDoneSelection() else onClearClipboard()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("×", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Row 1: Cut | Copy | Move
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FloatingActionTile(
                        label = "Cut",
                        icon = "✂",
                        bgColor = Color(0xFF7C3AED),
                        enabled = hasSelection,
                        onClick = onCut,
                        modifier = Modifier.weight(1f)
                    )
                    FloatingActionTile(
                        label = "Copy",
                        icon = "⧉",
                        bgColor = Color(0xFF2563EB),
                        enabled = hasSelection,
                        onClick = onCopy,
                        modifier = Modifier.weight(1f)
                    )
                    FloatingActionTile(
                        label = "Move",
                        icon = "⇄",
                        bgColor = Color(0xFFD97706),
                        enabled = hasSelection,
                        onClick = onMove,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Row 2: Paste | Permanent Delete | Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FloatingActionTile(
                        label = "Paste",
                        icon = "📋",
                        bgColor = Color(0xFF0D9488),
                        enabled = hasClipboard && pasteEnabled,
                        onClick = onPaste,
                        modifier = Modifier.weight(1f)
                    )
                    FloatingActionTile(
                        label = "Perm Delete",
                        icon = "🗑",
                        bgColor = Color(0xFFDC2626),
                        enabled = hasSelection,
                        onClick = onPermanentDelete,
                        modifier = Modifier.weight(1f)
                    )
                    FloatingActionTile(
                        label = "Share",
                        icon = "↗",
                        bgColor = Color(0xFF16A34A),
                        enabled = hasSelection,
                        onClick = onShare,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Row 3: Move to Vault (for selected files or folders)
                if (hasSelection) {
                    FloatingActionTile(
                        label = "Move to Vault",
                        icon = "🔒",
                        bgColor = Color(0xFF4F46E5),
                        enabled = canMoveToVault,
                        onClick = onMoveToVault,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingActionTile(
    label: String,
    icon: String,
    bgColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) bgColor else MaterialTheme.colorScheme.surfaceContainer)
            .border(
                1.dp,
                if (enabled) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                RoundedCornerShape(12.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = icon,
            fontSize = 13.sp,
            color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
