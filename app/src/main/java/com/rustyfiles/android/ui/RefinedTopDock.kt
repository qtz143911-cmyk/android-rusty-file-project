package com.rustyfiles.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private enum class TopDockItem(val tooltip: String) {
    BACK("Back"),
    HOME("Home"),
    REFRESH("Refresh"),
    THEME("Theme"),
    MENU("Menu"),
    ANALYZER("Storage"),
    CLEAN("Clean"),
    SETTINGS("Settings"),
    EXIT("Exit")
}

/**
 * Refined & Harmonious gradient top dock matching the user's screenshot:
 * vibrant blue -> violet -> magenta pill bar with crisp vector icons,
 * translucent circle active/exit halos, and floating dark tooltip pill.
 */
@Composable
fun RefinedTopDock(
    canGoUp: Boolean,
    gridView: Boolean,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleMenu: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenCleaner: () -> Unit,
    onOpenSettings: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTooltip by remember { mutableStateOf<String?>(null) }
    var activeItem by remember { mutableStateOf<TopDockItem?>(TopDockItem.HOME) }

    LaunchedEffect(activeTooltip) {
        if (activeTooltip != null) {
            delay(1300L)
            activeTooltip = null
        }
    }

    fun trigger(item: TopDockItem, label: String = item.tooltip, action: () -> Unit) {
        activeItem = item
        activeTooltip = label
        action()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Floating dark tooltip pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = activeTooltip != null,
                enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.9f, animationSpec = tween(120)),
                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180))
            ) {
                Box(
                    modifier = Modifier
                        .shadow(6.dp, RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF111827))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeTooltip.orEmpty(),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        // Dual-tone dark pill bar with crisp light-colored icons
        val lightIconTint = Color(0xFFE2E8F0)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color(0xFF0F172A).copy(alpha = 0.55f),
                    spotColor = Color(0xFF312E81).copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF0F172A), // Deep slate navy
                            Color(0xFF1E1B4B)  // Deep midnight indigo
                        )
                    )
                )
                .border(1.dp, Color(0xFFCBD5E1).copy(alpha = 0.24f), RoundedCornerShape(24.dp))
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockIconButton(
                enabled = canGoUp,
                active = activeItem == TopDockItem.BACK && canGoUp,
                activeBg = Color.White.copy(alpha = 0.16f),
                onClick = { trigger(TopDockItem.BACK) { onBack() } }
            ) {
                TopDockGlyph(TopDockItem.BACK, isDarkTheme, gridView, lightIconTint)
            }
            DockIconButton(
                enabled = true,
                active = activeItem == TopDockItem.HOME,
                activeBg = Color.White.copy(alpha = 0.16f),
                onClick = { trigger(TopDockItem.HOME) { onHome() } }
            ) {
                TopDockGlyph(TopDockItem.HOME, isDarkTheme, gridView, lightIconTint)
            }
            DockIconButton(
                enabled = true,
                active = activeItem == TopDockItem.REFRESH,
                activeBg = Color.White.copy(alpha = 0.16f),
                onClick = { trigger(TopDockItem.REFRESH) { onRefresh() } }
            ) {
                TopDockGlyph(TopDockItem.REFRESH, isDarkTheme, gridView, lightIconTint)
            }
            DockIconButton(
                enabled = true,
                active = activeItem == TopDockItem.THEME,
                activeBg = Color.White.copy(alpha = 0.16f),
                onClick = {
                    trigger(
                        TopDockItem.THEME,
                        if (isDarkTheme) "Light mode" else "Dark mode"
                    ) { onToggleTheme() }
                }
            ) {
                TopDockGlyph(TopDockItem.THEME, isDarkTheme, gridView, lightIconTint)
            }

            // Frosted vertical divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(Color(0xFFCBD5E1).copy(alpha = 0.25f))
            )

            DockIconButton(
                enabled = true,
                active = activeItem == TopDockItem.MENU,
                activeBg = Color.White.copy(alpha = 0.14f),
                onClick = { trigger(TopDockItem.MENU, "Menu") { onToggleMenu() } }
            ) {
                TopDockGlyph(TopDockItem.MENU, isDarkTheme, gridView, lightIconTint)
            }
            DockIconButton(
                enabled = true,
                active = activeItem == TopDockItem.ANALYZER,
                activeBg = Color.White.copy(alpha = 0.14f),
                onClick = { trigger(TopDockItem.ANALYZER) { onOpenAnalyzer() } }
            ) {
                TopDockGlyph(TopDockItem.ANALYZER, isDarkTheme, gridView, lightIconTint)
            }
            DockIconButton(
                enabled = true,
                active = activeItem == TopDockItem.CLEAN,
                activeBg = Color.White.copy(alpha = 0.14f),
                onClick = { trigger(TopDockItem.CLEAN) { onOpenCleaner() } }
            ) {
                TopDockGlyph(TopDockItem.CLEAN, isDarkTheme, gridView, lightIconTint)
            }
            DockIconButton(
                enabled = true,
                active = activeItem == TopDockItem.SETTINGS,
                activeBg = Color.White.copy(alpha = 0.14f),
                onClick = { trigger(TopDockItem.SETTINGS) { onOpenSettings() } }
            ) {
                TopDockGlyph(TopDockItem.SETTINGS, isDarkTheme, gridView, lightIconTint)
            }

            // Translucent harmonious Exit button (matches screenshot)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.24f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { trigger(TopDockItem.EXIT) { onExit() } },
                contentAlignment = Alignment.Center
            ) {
                TopDockGlyph(TopDockItem.EXIT, isDarkTheme, gridView, Color.White)
            }
        }
    }
}

@Composable
private fun DockIconButton(
    enabled: Boolean,
    active: Boolean,
    activeBg: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (active) activeBg else Color.Transparent,
        animationSpec = tween(160),
        label = "dock_item_bg"
    )
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(bg)
            .then(
                if (active) Modifier.border(0.8.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                else Modifier
            )
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun TopDockGlyph(
    item: TopDockItem,
    isDarkTheme: Boolean,
    gridView: Boolean,
    tint: Color
) {
    Canvas(modifier = Modifier.size(17.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (item) {
            TopDockItem.BACK -> {
                drawLine(tint, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), stroke.width, StrokeCap.Round)
                val p = Path().apply {
                    moveTo(w * 0.48f, h * 0.24f)
                    lineTo(w * 0.20f, h * 0.50f)
                    lineTo(w * 0.48f, h * 0.76f)
                }
                drawPath(p, tint, style = stroke)
            }
            TopDockItem.HOME -> {
                val p = Path().apply {
                    moveTo(w * 0.15f, h * 0.46f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.85f, h * 0.46f)
                    lineTo(w * 0.85f, h * 0.84f)
                    lineTo(w * 0.15f, h * 0.84f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawRect(tint, Offset(w * 0.40f, h * 0.56f), Size(w * 0.20f, h * 0.28f), style = stroke)
            }
            TopDockItem.REFRESH -> {
                drawArc(
                    color = tint,
                    startAngle = -35f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(w * 0.16f, h * 0.16f),
                    size = Size(w * 0.68f, h * 0.68f),
                    style = stroke
                )
                val arrow = Path().apply {
                    moveTo(w * 0.62f, h * 0.14f)
                    lineTo(w * 0.84f, h * 0.20f)
                    lineTo(w * 0.76f, h * 0.42f)
                }
                drawPath(arrow, tint, style = stroke)
            }
            TopDockItem.THEME -> {
                if (isDarkTheme) {
                    val p = Path().apply {
                        moveTo(w * 0.66f, h * 0.16f)
                        cubicTo(w * 0.34f, h * 0.18f, w * 0.18f, h * 0.42f, w * 0.24f, h * 0.66f)
                        cubicTo(w * 0.30f, h * 0.84f, w * 0.56f, h * 0.90f, w * 0.78f, h * 0.74f)
                        cubicTo(w * 0.56f, h * 0.72f, w * 0.44f, h * 0.52f, w * 0.50f, h * 0.32f)
                        cubicTo(w * 0.54f, h * 0.24f, w * 0.60f, h * 0.19f, w * 0.66f, h * 0.16f)
                        close()
                    }
                    drawPath(p, tint, style = stroke)
                } else {
                    drawCircle(tint, radius = w * 0.22f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                    for (i in 0 until 8) {
                        val a = i * (Math.PI / 4.0)
                        drawLine(
                            tint,
                            Offset((w * 0.50f + cos(a) * w * 0.34f).toFloat(), (h * 0.50f + sin(a) * h * 0.34f).toFloat()),
                            Offset((w * 0.50f + cos(a) * w * 0.44f).toFloat(), (h * 0.50f + sin(a) * h * 0.44f).toFloat()),
                            stroke.width,
                            StrokeCap.Round
                        )
                    }
                }
            }
            TopDockItem.MENU -> {
                if (gridView) {
                    drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), stroke.width, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.82f, h * 0.50f), stroke.width, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.18f, h * 0.72f), Offset(w * 0.82f, h * 0.72f), stroke.width, StrokeCap.Round)
                } else {
                    val s = w * 0.27f
                    drawRect(tint, Offset(w * 0.18f, h * 0.18f), Size(s, s), style = stroke)
                    drawRect(tint, Offset(w * 0.55f, h * 0.18f), Size(s, s), style = stroke)
                    drawRect(tint, Offset(w * 0.18f, h * 0.55f), Size(s, s), style = stroke)
                    drawRect(tint, Offset(w * 0.55f, h * 0.55f), Size(s, s), style = stroke)
                }
            }
            TopDockItem.ANALYZER -> {
                drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.50f, h * 0.16f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.80f, h * 0.64f), stroke.width, StrokeCap.Round)
            }
            TopDockItem.CLEAN -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.60f, h * 0.40f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.60f, h * 0.60f)
                    lineTo(w * 0.50f, h * 0.88f)
                    lineTo(w * 0.40f, h * 0.60f)
                    lineTo(w * 0.12f, h * 0.50f)
                    lineTo(w * 0.40f, h * 0.40f)
                    close()
                }
                drawPath(p, tint, style = stroke)
            }
            TopDockItem.SETTINGS -> {
                drawCircle(tint, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawCircle(tint, radius = w * 0.31f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                for (i in 0 until 8) {
                    val a = i * (Math.PI / 4.0)
                    drawLine(
                        tint,
                        Offset((w * 0.50f + cos(a) * w * 0.33f).toFloat(), (h * 0.50f + sin(a) * h * 0.33f).toFloat()),
                        Offset((w * 0.50f + cos(a) * w * 0.43f).toFloat(), (h * 0.50f + sin(a) * h * 0.43f).toFloat()),
                        w * 0.12f,
                        StrokeCap.Round
                    )
                }
            }
            TopDockItem.EXIT -> {
                val frame = Path().apply {
                    moveTo(w * 0.52f, h * 0.18f)
                    lineTo(w * 0.20f, h * 0.18f)
                    lineTo(w * 0.20f, h * 0.82f)
                    lineTo(w * 0.52f, h * 0.82f)
                }
                drawPath(frame, tint, style = stroke)
                drawLine(tint, Offset(w * 0.42f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), stroke.width, StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(w * 0.66f, h * 0.32f)
                    lineTo(w * 0.84f, h * 0.50f)
                    lineTo(w * 0.66f, h * 0.68f)
                }
                drawPath(arrow, tint, style = stroke)
            }
        }
    }
}
