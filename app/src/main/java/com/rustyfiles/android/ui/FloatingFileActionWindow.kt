package com.rustyfiles.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class ActionChipIcon {
    CUT,
    COPY,
    PASTE,
    VAULT,
    RENAME,
    DELETE,
    INFO
}

/**
 * Compact floating Action Chips toolbar modeled after the user's dark prototype screenshot.
 * Shown strictly when at least one file or folder is selected in Browse so it never wastes space.
 * Provides crisp vector-icon chips for Cut, Copy, Paste, Move to Vault, Rename, Permanent Delete, and File Info.
 */
@Composable
fun FloatingFileActionWindow(
    visible: Boolean,
    selectedCount: Int,
    allCurrentSelected: Boolean,
    isMultiSelect: Boolean = true,
    pasteEnabled: Boolean,
    canMoveToVault: Boolean = true,
    canRename: Boolean = true,
    onToggleMultiSelect: (Boolean) -> Unit = {},
    onToggleSelectAll: () -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onMoveToVault: () -> Unit = {},
    onRename: () -> Unit = {},
    onPermanentDelete: () -> Unit,
    onFileInfo: () -> Unit = {},
    onDoneSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && selectedCount > 0,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color(0xFF1D4ED8).copy(alpha = 0.30f)
                )
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0F172A).copy(alpha = 0.97f))
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(18.dp))
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact header matching screenshot: badge + "X selected / Choose an action" + mode & close controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF172554))
                        .border(1.dp, Color(0xFF2563EB).copy(alpha = 0.55f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    FolderGlyph(tint = Color(0xFF60A5FA), size = 15.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$selectedCount selected",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFF8FAFC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Choose an action below",
                        fontSize = 9.5.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1E293B))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(false to "Single", true to "Multi").forEach { (multi, label) ->
                        val active = isMultiSelect == multi
                        Text(
                            text = label,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else Color(0xFF94A3B8),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) Color(0xFF2563EB) else Color.Transparent)
                                .clickable { onToggleMultiSelect(multi) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (isMultiSelect) {
                    Text(
                        text = if (allCurrentSelected) "None" else "All",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF93C5FD),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF172554))
                            .clickable(onClick = onToggleSelectAll)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E293B))
                        .clickable(onClick = onDoneSelection),
                    contentAlignment = Alignment.Center
                ) {
                    Text("×", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFCBD5E1))
                }
            }

            // Single horizontal row of compact Action Chips:
            // Cut | Copy | Paste | Move to Vault | Rename | Permanent Delete | File Info
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionIconChip(
                    icon = ActionChipIcon.CUT,
                    label = "Cut",
                    bgColor = Color(0xFF1E293B),
                    borderColor = Color(0xFF334155),
                    contentColor = Color(0xFFE2E8F0),
                    enabled = true,
                    onClick = onCut
                )
                ActionIconChip(
                    icon = ActionChipIcon.COPY,
                    label = "Copy",
                    bgColor = Color(0xFF172554),
                    borderColor = Color(0xFF3B82F6),
                    contentColor = Color(0xFF93C5FD),
                    enabled = true,
                    onClick = onCopy
                )
                ActionIconChip(
                    icon = ActionChipIcon.PASTE,
                    label = "Paste",
                    bgColor = Color(0xFF1E293B),
                    borderColor = if (pasteEnabled) Color(0xFF0D9488) else Color(0xFF334155),
                    contentColor = if (pasteEnabled) Color(0xFF5EEAD4) else Color(0xFFE2E8F0),
                    enabled = pasteEnabled,
                    onClick = onPaste
                )
                ActionIconChip(
                    icon = ActionChipIcon.VAULT,
                    label = "Vault",
                    bgColor = Color(0xFF1E1B4B),
                    borderColor = Color(0xFF6366F1),
                    contentColor = Color(0xFFC7D2FE),
                    enabled = canMoveToVault,
                    onClick = onMoveToVault
                )
                ActionIconChip(
                    icon = ActionChipIcon.RENAME,
                    label = "Rename",
                    bgColor = Color(0xFF1E293B),
                    borderColor = Color(0xFF334155),
                    contentColor = Color(0xFFE2E8F0),
                    enabled = canRename,
                    onClick = onRename
                )
                ActionIconChip(
                    icon = ActionChipIcon.DELETE,
                    label = "Delete",
                    bgColor = Color(0xFF3B1219),
                    borderColor = Color(0xFF9F1239),
                    contentColor = Color(0xFFFDA4AF),
                    enabled = true,
                    onClick = onPermanentDelete
                )
                ActionIconChip(
                    icon = ActionChipIcon.INFO,
                    label = "Info",
                    bgColor = Color(0xFF1E293B),
                    borderColor = Color(0xFF334155),
                    contentColor = Color(0xFFE2E8F0),
                    enabled = true,
                    onClick = onFileInfo
                )
            }
        }
    }
}

@Composable
private fun ActionIconChip(
    icon: ActionChipIcon,
    label: String,
    bgColor: Color,
    borderColor: Color,
    contentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        ActionVectorIcon(icon = icon, tint = contentColor)
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun ActionVectorIcon(icon: ActionChipIcon, tint: Color) {
    Canvas(modifier = Modifier.size(14.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.125f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            ActionChipIcon.CUT -> {
                drawCircle(tint, radius = w * 0.16f, center = Offset(w * 0.25f, h * 0.74f), style = stroke)
                drawCircle(tint, radius = w * 0.16f, center = Offset(w * 0.25f, h * 0.26f), style = stroke)
                drawLine(tint, Offset(w * 0.38f, h * 0.65f), Offset(w * 0.88f, h * 0.22f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.38f, h * 0.35f), Offset(w * 0.88f, h * 0.78f), stroke.width, StrokeCap.Round)
            }
            ActionChipIcon.COPY -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.34f, h * 0.30f),
                    size = Size(w * 0.52f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                val back = Path().apply {
                    moveTo(w * 0.62f, h * 0.16f)
                    lineTo(w * 0.20f, h * 0.16f)
                    lineTo(w * 0.14f, h * 0.22f)
                    lineTo(w * 0.14f, h * 0.68f)
                }
                drawPath(back, tint, style = stroke)
            }
            ActionChipIcon.PASTE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.20f, h * 0.22f),
                    size = Size(w * 0.60f, h * 0.66f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.34f, h * 0.11f),
                    size = Size(w * 0.32f, h * 0.16f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                    style = stroke
                )
            }
            ActionChipIcon.VAULT -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.18f, h * 0.44f),
                    size = Size(w * 0.64f, h * 0.44f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.28f, h * 0.12f),
                    size = Size(w * 0.44f, h * 0.56f),
                    style = stroke
                )
                drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.66f))
            }
            ActionChipIcon.RENAME -> {
                val p = Path().apply {
                    moveTo(w * 0.18f, h * 0.82f)
                    lineTo(w * 0.26f, h * 0.56f)
                    lineTo(w * 0.68f, h * 0.14f)
                    lineTo(w * 0.86f, h * 0.32f)
                    lineTo(w * 0.44f, h * 0.74f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawLine(tint, Offset(w * 0.58f, h * 0.24f), Offset(w * 0.76f, h * 0.42f), stroke.width, StrokeCap.Round)
            }
            ActionChipIcon.DELETE -> {
                drawLine(tint, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.38f, h * 0.14f), Offset(w * 0.62f, h * 0.14f), stroke.width, StrokeCap.Round)
                val body = Path().apply {
                    moveTo(w * 0.26f, h * 0.26f)
                    lineTo(w * 0.30f, h * 0.84f)
                    lineTo(w * 0.70f, h * 0.84f)
                    lineTo(w * 0.74f, h * 0.26f)
                }
                drawPath(body, tint, style = stroke)
                drawLine(tint, Offset(w * 0.43f, h * 0.42f), Offset(w * 0.43f, h * 0.70f), stroke.width * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.57f, h * 0.42f), Offset(w * 0.57f, h * 0.70f), stroke.width * 0.85f, StrokeCap.Round)
            }
            ActionChipIcon.INFO -> {
                drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.31f))
                drawLine(tint, Offset(w * 0.50f, h * 0.47f), Offset(w * 0.50f, h * 0.72f), stroke.width, StrokeCap.Round)
            }
        }
    }
}
