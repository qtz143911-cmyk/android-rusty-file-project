package com.rustyfiles.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class AppTab(val label: String, val accentColor: Color) {
    HOME("Home", Color(0xFFA5B4FC)),
    BROWSE("Browse", Color(0xFF7DD3FC)),
    CLEAN("Clean", Color(0xFF34D399)),
    ANALYZE("Analyze", Color(0xFF67E8F9)),
    VAULT("Vault", Color(0xFFC4B5FD)),
    TOOLS("Tools", Color(0xFFFCD34D))
}

private val BOTTOM_DOCK_TABS = listOf(
    AppTab.HOME,
    AppTab.BROWSE,
    AppTab.CLEAN,
    AppTab.ANALYZE,
    AppTab.TOOLS
)

@Composable
fun AppBottomNavBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val barBrush = Brush.horizontalGradient(
        colors = listOf(
            Color(0xFF0F172A), // Deep slate navy
            Color(0xFF1E1B4B)  // Deep midnight indigo
        )
    )
    val barBorder = Color(0xFFCBD5E1).copy(alpha = 0.24f)
    val inactiveTint = Color(0xFFCBD5E1)
    val cleanSelected = activeTab == AppTab.CLEAN
    val cleanScale by animateFloatAsState(
        targetValue = if (cleanSelected) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "clean_fab_scale"
    )
    val cleanLabelColor by animateColorAsState(
        targetValue = if (cleanSelected) AppTab.CLEAN.accentColor else inactiveTint,
        animationSpec = tween(180),
        label = "clean_label_color"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
    ) {
        // Floating dual-tone dark pill bar container (leaves 20.dp top headroom for elevated Clean action)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp)
                .height(68.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color(0xFF0F172A).copy(alpha = 0.55f),
                    spotColor = Color(0xFF312E81).copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(barBrush)
                .border(1.dp, barBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BOTTOM_DOCK_TABS.forEach { tab ->
                if (tab == AppTab.CLEAN) {
                    // Reserve center slot; the floating emerald button sits above
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { onSelectTab(AppTab.CLEAN) }
                            .padding(top = 34.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 11.5.sp,
                            fontWeight = if (cleanSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = cleanLabelColor,
                            maxLines = 1
                        )
                    }
                } else {
                    val selected = tab == activeTab
                    val tint by animateColorAsState(
                        targetValue = if (selected) tab.accentColor else inactiveTint,
                        animationSpec = tween(180),
                        label = "nav_tint_${tab.name}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                        label = "nav_scale_${tab.name}"
                    )
                    val lensAlpha by animateFloatAsState(
                        targetValue = if (selected) 1f else 0f,
                        animationSpec = tween(260),
                        label = "nav_lens_${tab.name}"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp, vertical = 5.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (selected) {
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.24f * lensAlpha),
                                            tab.accentColor.copy(alpha = 0.16f * lensAlpha),
                                            Color.White.copy(alpha = 0.08f * lensAlpha)
                                        )
                                    )
                                } else {
                                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) Color.White.copy(alpha = 0.42f * lensAlpha) else Color.Transparent,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { onSelectTab(tab) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier.scale(iconScale),
                            contentAlignment = Alignment.Center
                        ) {
                            BottomNavGlyph(tab = tab, tint = tint, filled = selected)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Elevated Center Action Button ("Clean")
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .scale(cleanScale)
                .size(56.dp)
                .shadow(
                    elevation = if (cleanSelected) 14.dp else 10.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF10C98F).copy(alpha = 0.45f),
                    spotColor = Color(0xFF0CB884).copy(alpha = 0.55f)
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1BE0A5),
                            Color(0xFF0DC18C)
                        )
                    )
                )
                .then(
                    if (cleanSelected) {
                        Modifier.border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    } else {
                        Modifier
                    }
                )
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onSelectTab(AppTab.CLEAN) },
            contentAlignment = Alignment.Center
        ) {
            BottomNavGlyph(tab = AppTab.CLEAN, tint = Color.White, filled = false)
        }
    }
}

@Composable
private fun BottomNavGlyph(tab: AppTab, tint: Color, filled: Boolean) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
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
                drawLine(
                    tint,
                    Offset(w * 0.50f, h * 0.14f),
                    Offset(w * 0.50f, h * 0.46f),
                    strokeWidth = w * 0.095f,
                    cap = StrokeCap.Round
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.22f, h * 0.46f),
                    size = Size(w * 0.56f, h * 0.36f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = Stroke(width = w * 0.095f)
                )
                drawLine(tint, Offset(w * 0.38f, h * 0.62f), Offset(w * 0.38f, h * 0.82f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.62f), Offset(w * 0.50f, h * 0.82f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.62f, h * 0.62f), Offset(w * 0.62f, h * 0.82f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }
            AppTab.ANALYZE -> {
                val inset = w * 0.13f
                val arcSize = Size(w - inset * 2f, h - inset * 2f)
                val sw = Stroke(width = w * 0.12f, cap = StrokeCap.Round)
                drawArc(
                    color = tint,
                    startAngle = -90f,
                    sweepAngle = if (filled) 220f else 195f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = sw
                )
                drawArc(
                    color = tint.copy(alpha = if (filled) 0.55f else 0.45f),
                    startAngle = 148f,
                    sweepAngle = 98f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = sw
                )
                drawCircle(
                    color = tint,
                    radius = w * 0.08f,
                    center = Offset(w * 0.5f, h * 0.5f)
                )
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
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.34f, h * 0.16f),
                    size = Size(w * 0.32f, h * 0.20f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                    style = stroke
                )
                if (filled) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.12f, h * 0.32f),
                        size = Size(w * 0.76f, h * 0.52f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    drawLine(Color.White, Offset(w * 0.12f, h * 0.54f), Offset(w * 0.88f, h * 0.54f), strokeWidth = w * 0.07f)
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
