package com.rustyfiles.android.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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
    MENU("View"),
    ANALYZER("Storage"),
    CLEAN("Clean"),
    SETTINGS("Settings"),
    EXIT("Exit")
}

private data class OrbPalette(
    val topLight: Color,
    val mid: Color,
    val bottomDark: Color,
    val shadowColor: Color
)

private fun orbPaletteFor(item: TopDockItem, isDarkTheme: Boolean): OrbPalette = when (item) {
    TopDockItem.BACK -> OrbPalette(Color(0xFF7CC4FF), Color(0xFF2563EB), Color(0xFF1E3A8A), Color(0xFF1D4ED8))
    TopDockItem.HOME -> OrbPalette(Color(0xFFA5B4FC), Color(0xFF4F46E5), Color(0xFF312E81), Color(0xFF4338CA))
    TopDockItem.REFRESH -> OrbPalette(Color(0xFF6EE7B7), Color(0xFF059669), Color(0xFF064E3B), Color(0xFF047857))
    TopDockItem.THEME -> if (isDarkTheme) {
        OrbPalette(Color(0xFFC4B5FD), Color(0xFF7C3AED), Color(0xFF4C1D95), Color(0xFF6D28D9))
    } else {
        OrbPalette(Color(0xFFFDE68A), Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFFD97706))
    }
    TopDockItem.MENU -> OrbPalette(Color(0xFF67E8F9), Color(0xFF0284C7), Color(0xFF0C4A6E), Color(0xFF0369A1))
    TopDockItem.ANALYZER -> OrbPalette(Color(0xFFD8B4FE), Color(0xFF9333EA), Color(0xFF581C87), Color(0xFF7E22CE))
    TopDockItem.CLEAN -> OrbPalette(Color(0xFF86EFAC), Color(0xFF16A34A), Color(0xFF14532D), Color(0xFF15803D))
    TopDockItem.SETTINGS -> OrbPalette(Color(0xFFCBD5E1), Color(0xFF475569), Color(0xFF0F172A), Color(0xFF334155))
    TopDockItem.EXIT -> OrbPalette(Color(0xFFFDA4AF), Color(0xFFE11D48), Color(0xFF881337), Color(0xFFBE123C))
}

/**
 * Light sky-blue top dock bar with 9 balanced 3D glossy tactile orb icons.
 * Uses equal flex slots so every icon stays crisp and properly sized in both
 * portrait and landscape orientations without clipping or shifting dock position.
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
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val barHeight = if (isLandscape) 46.dp else 52.dp
    val orbSize = if (isLandscape) 31.dp else 33.dp
    val glyphSize = if (isLandscape) 15.dp else 16.dp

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
                .height(if (isLandscape) 18.dp else 20.dp),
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
                        .background(Color(0xFF0F172A))
                        .border(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeTooltip.orEmpty(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        // Light blue ("halke blue") pill dock with soft glossy rim and 3D icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .shadow(
                    elevation = 8.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color(0xFF38BDF8).copy(alpha = 0.28f),
                    spotColor = Color(0xFF0284C7).copy(alpha = 0.26f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFEAF6FF), // Highlighted ice blue top edge
                            Color(0xFFD4ECFF), // Soft sky blue body
                            Color(0xFFC2E2FC)  // Subtle deeper light-blue base
                        )
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f),
                            Color(0xFF7DD3FC).copy(alpha = 0.72f)
                        )
                    ),
                    shape = RoundedCornerShape(26.dp)
                )
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val leftItems = listOf(
                TopDockItem.BACK,
                TopDockItem.HOME,
                TopDockItem.REFRESH,
                TopDockItem.THEME
            )
            leftItems.forEach { item ->
                val enabled = if (item == TopDockItem.BACK) canGoUp else true
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Dock3DOrbButton(
                        item = item,
                        orbSize = orbSize,
                        glyphSize = glyphSize,
                        enabled = enabled,
                        active = activeItem == item && enabled,
                        isDarkTheme = isDarkTheme,
                        gridView = gridView,
                        onClick = {
                            when (item) {
                                TopDockItem.BACK -> trigger(item) { onBack() }
                                TopDockItem.HOME -> trigger(item) { onHome() }
                                TopDockItem.REFRESH -> trigger(item) { onRefresh() }
                                TopDockItem.THEME -> trigger(
                                    item,
                                    if (isDarkTheme) "Light mode" else "Dark mode"
                                ) { onToggleTheme() }
                                else -> {}
                            }
                        }
                    )
                }
            }

            // Crisp sky-blue vertical separator
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(1.dp)
                    .height(if (isLandscape) 22.dp else 26.dp)
                    .background(Color(0xFF0284C7).copy(alpha = 0.28f))
            )

            val rightItems = listOf(
                TopDockItem.MENU,
                TopDockItem.ANALYZER,
                TopDockItem.CLEAN,
                TopDockItem.SETTINGS,
                TopDockItem.EXIT
            )
            rightItems.forEach { item ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Dock3DOrbButton(
                        item = item,
                        orbSize = orbSize,
                        glyphSize = glyphSize,
                        enabled = true,
                        active = activeItem == item,
                        isDarkTheme = isDarkTheme,
                        gridView = gridView,
                        onClick = {
                            when (item) {
                                TopDockItem.MENU -> trigger(item, if (gridView) "List view" else "Grid view") { onToggleMenu() }
                                TopDockItem.ANALYZER -> trigger(item) { onOpenAnalyzer() }
                                TopDockItem.CLEAN -> trigger(item) { onOpenCleaner() }
                                TopDockItem.SETTINGS -> trigger(item) { onOpenSettings() }
                                TopDockItem.EXIT -> trigger(item) { onExit() }
                                else -> {}
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Dock3DOrbButton(
    item: TopDockItem,
    orbSize: Dp,
    glyphSize: Dp,
    enabled: Boolean,
    active: Boolean,
    isDarkTheme: Boolean,
    gridView: Boolean,
    onClick: () -> Unit
) {
    val pal = orbPaletteFor(item, isDarkTheme)
    val scale by animateFloatAsState(
        targetValue = if (active) 1.08f else 1f,
        animationSpec = tween(150),
        label = "orb_scale_${item.name}"
    )

    Box(
        modifier = Modifier
            .scale(scale)
            .size(orbSize)
            .shadow(
                elevation = if (active) 7.dp else 4.dp,
                shape = CircleShape,
                ambientColor = pal.shadowColor.copy(alpha = 0.55f),
                spotColor = pal.shadowColor.copy(alpha = 0.65f)
            )
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // 3D glossy spherical base + bottom rim + top-left specular glass reflection
        Canvas(modifier = Modifier.size(orbSize)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = w * 0.5f

            // Outer 3D body gradient (top-lit sphere)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(pal.topLight, pal.mid, pal.bottomDark),
                    center = Offset(w * 0.34f, h * 0.26f),
                    radius = w * 0.92f
                ),
                radius = r,
                center = Offset(cx, cy)
            )
            // Darker lower crescent rim for 3D thickness
            drawArc(
                color = pal.bottomDark.copy(alpha = 0.85f),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.04f, h * 0.04f),
                size = Size(w * 0.92f, h * 0.92f),
                style = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
            )
            // Glossy upper specular dome highlight
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.62f),
                        Color.White.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    startY = h * 0.06f,
                    endY = h * 0.48f
                ),
                topLeft = Offset(w * 0.18f, h * 0.06f),
                size = Size(w * 0.64f, h * 0.40f)
            )
            // Crisp specular glint dot
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = w * 0.065f,
                center = Offset(w * 0.31f, h * 0.23f)
            )
            // Active ring halo or crisp subtle edge
            drawCircle(
                color = if (active) Color.White else Color.White.copy(alpha = 0.40f),
                radius = r - w * 0.03f,
                center = Offset(cx, cy),
                style = Stroke(width = if (active) w * 0.075f else w * 0.03f)
            )
        }

        // Embossed 3D white vector glyph with subtle offset drop shadow
        TopDock3DGlyph(
            item = item,
            isDarkTheme = isDarkTheme,
            gridView = gridView,
            glyphSize = glyphSize
        )
    }
}

@Composable
private fun TopDock3DGlyph(
    item: TopDockItem,
    isDarkTheme: Boolean,
    gridView: Boolean,
    glyphSize: Dp
) {
    Canvas(modifier = Modifier.size(glyphSize)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.135f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val shadowTint = Color(0xFF0F172A).copy(alpha = 0.36f)
        val mainTint = Color.White

        fun drawGlyph(tint: Color) {
            when (item) {
                TopDockItem.BACK -> {
                    drawLine(tint, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), stroke.width, StrokeCap.Round)
                    val p = Path().apply {
                        moveTo(w * 0.48f, h * 0.23f)
                        lineTo(w * 0.20f, h * 0.50f)
                        lineTo(w * 0.48f, h * 0.77f)
                    }
                    drawPath(p, tint, style = stroke)
                }
                TopDockItem.HOME -> {
                    val p = Path().apply {
                        moveTo(w * 0.14f, h * 0.46f)
                        lineTo(w * 0.50f, h * 0.14f)
                        lineTo(w * 0.86f, h * 0.46f)
                        lineTo(w * 0.86f, h * 0.84f)
                        lineTo(w * 0.14f, h * 0.84f)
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
                        topLeft = Offset(w * 0.15f, h * 0.15f),
                        size = Size(w * 0.70f, h * 0.70f),
                        style = stroke
                    )
                    val arrow = Path().apply {
                        moveTo(w * 0.62f, h * 0.13f)
                        lineTo(w * 0.85f, h * 0.20f)
                        lineTo(w * 0.77f, h * 0.42f)
                    }
                    drawPath(arrow, tint, style = stroke)
                }
                TopDockItem.THEME -> {
                    if (isDarkTheme) {
                        val p = Path().apply {
                            moveTo(w * 0.66f, h * 0.14f)
                            cubicTo(w * 0.34f, h * 0.18f, w * 0.17f, h * 0.42f, w * 0.24f, h * 0.66f)
                            cubicTo(w * 0.30f, h * 0.85f, w * 0.56f, h * 0.90f, w * 0.78f, h * 0.74f)
                            cubicTo(w * 0.56f, h * 0.72f, w * 0.44f, h * 0.52f, w * 0.50f, h * 0.32f)
                            cubicTo(w * 0.54f, h * 0.24f, w * 0.60f, h * 0.19f, w * 0.66f, h * 0.14f)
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
                                Offset((w * 0.50f + cos(a) * w * 0.45f).toFloat(), (h * 0.50f + sin(a) * h * 0.45f).toFloat()),
                                stroke.width,
                                StrokeCap.Round
                            )
                        }
                    }
                }
                TopDockItem.MENU -> {
                    if (gridView) {
                        drawLine(tint, Offset(w * 0.17f, h * 0.27f), Offset(w * 0.83f, h * 0.27f), stroke.width, StrokeCap.Round)
                        drawLine(tint, Offset(w * 0.17f, h * 0.50f), Offset(w * 0.83f, h * 0.50f), stroke.width, StrokeCap.Round)
                        drawLine(tint, Offset(w * 0.17f, h * 0.73f), Offset(w * 0.83f, h * 0.73f), stroke.width, StrokeCap.Round)
                    } else {
                        val s = w * 0.28f
                        drawRect(tint, Offset(w * 0.17f, h * 0.17f), Size(s, s), style = stroke)
                        drawRect(tint, Offset(w * 0.55f, h * 0.17f), Size(s, s), style = stroke)
                        drawRect(tint, Offset(w * 0.17f, h * 0.55f), Size(s, s), style = stroke)
                        drawRect(tint, Offset(w * 0.55f, h * 0.55f), Size(s, s), style = stroke)
                    }
                }
                TopDockItem.ANALYZER -> {
                    drawCircle(tint, radius = w * 0.35f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                    drawLine(tint, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.50f, h * 0.15f), stroke.width, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.81f, h * 0.64f), stroke.width, StrokeCap.Round)
                }
                TopDockItem.CLEAN -> {
                    val p = Path().apply {
                        moveTo(w * 0.50f, h * 0.10f)
                        lineTo(w * 0.60f, h * 0.40f)
                        lineTo(w * 0.90f, h * 0.50f)
                        lineTo(w * 0.60f, h * 0.60f)
                        lineTo(w * 0.50f, h * 0.90f)
                        lineTo(w * 0.40f, h * 0.60f)
                        lineTo(w * 0.10f, h * 0.50f)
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
                            Offset((w * 0.50f + cos(a) * w * 0.44f).toFloat(), (h * 0.50f + sin(a) * h * 0.44f).toFloat()),
                            w * 0.13f,
                            StrokeCap.Round
                        )
                    }
                }
                TopDockItem.EXIT -> {
                    val frame = Path().apply {
                        moveTo(w * 0.52f, h * 0.17f)
                        lineTo(w * 0.19f, h * 0.17f)
                        lineTo(w * 0.19f, h * 0.83f)
                        lineTo(w * 0.52f, h * 0.83f)
                    }
                    drawPath(frame, tint, style = stroke)
                    drawLine(tint, Offset(w * 0.42f, h * 0.50f), Offset(w * 0.85f, h * 0.50f), stroke.width, StrokeCap.Round)
                    val arrow = Path().apply {
                        moveTo(w * 0.66f, h * 0.31f)
                        lineTo(w * 0.85f, h * 0.50f)
                        lineTo(w * 0.66f, h * 0.69f)
                    }
                    drawPath(arrow, tint, style = stroke)
                }
            }
        }

        // Embossed shadow pass beneath glyph
        withTransform({ translate(left = 0f, top = h * 0.08f) }) {
            drawGlyph(shadowTint)
        }
        drawGlyph(mainTint)
    }
}
