package com.rustyfiles.android.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Glassmorphism Floating Dock matching the reference design:
 * Vibrant blue->purple->pink rounded backdrop, frosted-glass pill container,
 * minimalist white vector icons (Back, Home, Refresh, Theme), subtle vertical divider,
 * and a coral-red circular Exit button with door-arrow glyph.
 */
@Composable
fun GlassFloatingDock(
    canGoBack: Boolean,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var refreshSpinCount by remember { mutableIntStateOf(0) }
    val refreshRotation by animateFloatAsState(
        targetValue = refreshSpinCount * 360f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "dock_refresh_spin"
    )
    val themeRotation by animateFloatAsState(
        targetValue = if (isDarkTheme) 0f else 180f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dock_theme_spin"
    )

    // Outer vibrant gradient card backdrop (Blue -> Purple -> Pink)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF5B73F5),
                        Color(0xFFA855F7),
                        Color(0xFFEC4899)
                    )
                )
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        // Inner frosted-glass floating pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.22f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(50)
                )
                .padding(start = 12.dp, end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Back arrow
            DockIconButton(enabled = canGoBack, onClick = onBack) {
                BackArrowGlyph(tint = Color.White.copy(alpha = if (canGoBack) 0.96f else 0.42f))
            }

            // Home outline icon
            DockIconButton(enabled = true, onClick = onHome) {
                HomeOutlineGlyph(tint = Color.White)
            }

            // Refresh spinning circular arrow
            DockIconButton(
                enabled = true,
                onClick = {
                    refreshSpinCount++
                    onRefresh()
                }
            ) {
                RefreshArrowGlyph(tint = Color.White, modifier = Modifier.rotate(refreshRotation))
            }

            // Dark / Light mode moon/sun icon
            DockIconButton(enabled = true, onClick = onToggleTheme) {
                if (isDarkTheme) {
                    MoonOutlineGlyph(tint = Color.White, modifier = Modifier.rotate(themeRotation))
                } else {
                    SunOutlineGlyph(tint = Color.White, modifier = Modifier.rotate(themeRotation))
                }
            }

            // Subtle vertical divider before Exit button
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(24.dp)
                    .background(Color.White.copy(alpha = 0.35f))
            )

            // Coral-red circular Exit button with door-arrow glyph
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4E5D))
                    .clickable(onClick = onExit),
                contentAlignment = Alignment.Center
            ) {
                ExitDoorGlyph(tint = Color.White)
            }
        }
    }
}

@Composable
private fun DockIconButton(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .alpha(if (enabled) 1f else 0.6f)
            .clip(CircleShape)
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
private fun BackArrowGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val s = w * 0.10f
        drawLine(tint, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), strokeWidth = s, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.45f, h * 0.26f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.45f, h * 0.74f)
        }
        drawPath(head, color = tint, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun HomeOutlineGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val s = w * 0.095f
        val roof = Path().apply {
            moveTo(w * 0.18f, h * 0.46f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.82f, h * 0.46f)
            lineTo(w * 0.82f, h * 0.82f)
            quadraticTo(w * 0.82f, h * 0.86f, w * 0.76f, h * 0.86f)
            lineTo(w * 0.24f, h * 0.86f)
            quadraticTo(w * 0.18f, h * 0.86f, w * 0.18f, h * 0.82f)
            close()
        }
        drawPath(roof, color = tint, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.41f, h * 0.58f),
            size = Size(w * 0.18f, h * 0.28f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            style = Stroke(width = s)
        )
    }
}

@Composable
private fun RefreshArrowGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val s = w * 0.10f
        drawArc(
            color = tint,
            startAngle = -20f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.16f),
            size = Size(w * 0.68f, h * 0.68f),
            style = Stroke(width = s, cap = StrokeCap.Round)
        )
        val arrow = Path().apply {
            moveTo(w * 0.60f, h * 0.12f)
            lineTo(w * 0.82f, h * 0.20f)
            lineTo(w * 0.72f, h * 0.42f)
        }
        drawPath(arrow, color = tint, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun MoonOutlineGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val s = w * 0.095f
        val p = Path().apply {
            moveTo(w * 0.58f, h * 0.18f)
            cubicTo(w * 0.30f, h * 0.16f, w * 0.14f, h * 0.42f, w * 0.24f, h * 0.66f)
            cubicTo(w * 0.34f, h * 0.88f, w * 0.66f, h * 0.90f, w * 0.80f, h * 0.68f)
            cubicTo(w * 0.56f, h * 0.72f, w * 0.42f, h * 0.44f, w * 0.58f, h * 0.18f)
            close()
        }
        drawPath(p, color = tint, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun SunOutlineGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val s = w * 0.095f
        val cx = w * 0.5f
        val cy = h * 0.5f
        drawCircle(color = tint, radius = w * 0.19f, center = Offset(cx, cy), style = Stroke(width = s))
        val rays = listOf(
            Offset(0.50f, 0.12f) to Offset(0.50f, 0.22f),
            Offset(0.50f, 0.78f) to Offset(0.50f, 0.88f),
            Offset(0.12f, 0.50f) to Offset(0.22f, 0.50f),
            Offset(0.78f, 0.50f) to Offset(0.88f, 0.50f),
            Offset(0.23f, 0.23f) to Offset(0.30f, 0.30f),
            Offset(0.70f, 0.70f) to Offset(0.77f, 0.77f),
            Offset(0.77f, 0.23f) to Offset(0.70f, 0.30f),
            Offset(0.30f, 0.70f) to Offset(0.23f, 0.77f)
        )
        rays.forEach { (start, end) ->
            drawLine(
                color = tint,
                start = Offset(w * start.x, h * start.y),
                end = Offset(w * end.x, h * end.y),
                strokeWidth = s,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun ExitDoorGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val s = w * 0.105f
        val door = Path().apply {
            moveTo(w * 0.52f, h * 0.18f)
            lineTo(w * 0.24f, h * 0.18f)
            quadraticTo(w * 0.16f, h * 0.18f, w * 0.16f, h * 0.26f)
            lineTo(w * 0.16f, h * 0.74f)
            quadraticTo(w * 0.16f, h * 0.82f, w * 0.24f, h * 0.82f)
            lineTo(w * 0.52f, h * 0.82f)
        }
        drawPath(door, color = tint, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.42f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), strokeWidth = s, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.66f, h * 0.33f)
            lineTo(w * 0.85f, h * 0.50f)
            lineTo(w * 0.66f, h * 0.67f)
        }
        drawPath(head, color = tint, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
