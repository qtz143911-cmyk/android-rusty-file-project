package com.rustyfiles.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class AppTab(val label: String) {
    HOME("Home"),
    BROWSE("Browse"),
    CLEAN("Clean"),
    VAULT("Vault"),
    TOOLS("Tools")
}

@Composable
fun AppBottomNavBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val pillBg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    else Color.Transparent,
                    animationSpec = tween(200),
                    label = "nav_pill"
                )
                val tint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(200),
                    label = "nav_tint"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { onSelectTab(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(pillBg)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BottomNavGlyph(tab = tab, tint = tint, filled = selected)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavGlyph(tab: AppTab, tint: Color, filled: Boolean) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (tab) {
            AppTab.HOME -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, h * 0.46f)
                    lineTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.86f, h * 0.46f)
                    lineTo(w * 0.86f, h * 0.86f)
                    lineTo(w * 0.62f, h * 0.86f)
                    lineTo(w * 0.62f, h * 0.58f)
                    lineTo(w * 0.38f, h * 0.58f)
                    lineTo(w * 0.38f, h * 0.86f)
                    lineTo(w * 0.14f, h * 0.86f)
                    close()
                }
                if (filled) drawPath(p, color = tint) else drawPath(p, color = tint, style = stroke)
            }
            AppTab.BROWSE -> {
                val p = Path().apply {
                    moveTo(w * 0.10f, h * 0.24f)
                    lineTo(w * 0.40f, h * 0.24f)
                    lineTo(w * 0.50f, h * 0.36f)
                    lineTo(w * 0.90f, h * 0.36f)
                    lineTo(w * 0.90f, h * 0.82f)
                    lineTo(w * 0.10f, h * 0.82f)
                    close()
                }
                if (filled) drawPath(p, color = tint) else drawPath(p, color = tint, style = stroke)
            }
            AppTab.CLEAN -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.46f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.22f, h * 0.46f),
                    size = Size(w * 0.56f, h * 0.38f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = if (filled) Stroke(width = stroke.width) else stroke
                )
                if (filled) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.24f, h * 0.48f),
                        size = Size(w * 0.52f, h * 0.34f),
                        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                    )
                }
                drawLine(if (filled) Color(0xFF11111B) else tint, Offset(w * 0.38f, h * 0.66f), Offset(w * 0.38f, h * 0.82f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(if (filled) Color(0xFF11111B) else tint, Offset(w * 0.50f, h * 0.66f), Offset(w * 0.50f, h * 0.82f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(if (filled) Color(0xFF11111B) else tint, Offset(w * 0.62f, h * 0.66f), Offset(w * 0.62f, h * 0.82f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
            }
            AppTab.VAULT -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.84f, h * 0.26f)
                    lineTo(w * 0.84f, h * 0.52f)
                    cubicTo(w * 0.84f, h * 0.72f, w * 0.68f, h * 0.84f, w * 0.50f, h * 0.90f)
                    cubicTo(w * 0.32f, h * 0.84f, w * 0.16f, h * 0.72f, w * 0.16f, h * 0.52f)
                    lineTo(w * 0.16f, h * 0.26f)
                    close()
                }
                if (filled) drawPath(p, color = tint) else drawPath(p, color = tint, style = stroke)
            }
            AppTab.TOOLS -> {
                // Toolbox briefcase handle
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.34f, h * 0.16f),
                    size = Size(w * 0.32f, h * 0.20f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                    style = stroke
                )
                // Briefcase body
                if (filled) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.12f, h * 0.32f),
                        size = Size(w * 0.76f, h * 0.52f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    drawLine(Color(0xFF11111B), Offset(w * 0.12f, h * 0.54f), Offset(w * 0.88f, h * 0.54f), strokeWidth = w * 0.07f)
                } else {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.12f, h * 0.32f),
                        size = Size(w * 0.76f, h * 0.52f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                        style = stroke
                    )
                    drawLine(tint, Offset(w * 0.12f, h * 0.54f), Offset(w * 0.88f, h * 0.54f), strokeWidth = stroke.width)
                }
            }
        }
    }
}
