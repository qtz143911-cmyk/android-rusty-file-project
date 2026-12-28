package com.rustyfiles.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.max
import kotlin.math.sin

/**
 * Pure GPU-accelerated Compose Canvas "Liquid Glass" transition overlay.
 * Triggered whenever the user opens a tab or action from the bottom dock.
 * Click-through (no pointerInput) so touches pass directly to the UI below.
 */
@Composable
fun LiquidGlassDockOverlay(
    triggerKey: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(1f) }

    LaunchedEffect(triggerKey) {
        if (triggerKey <= 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
        )
    }

    val p = progress.value
    if (triggerKey <= 0 || p >= 0.999f) return

    // Smooth bell-curve fade so the glass wave shimmers in and dissolves cleanly
    val envelope = sin(p * Math.PI).toFloat().coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val maxRadius = max(w, h) * 1.15f
        val origin = Offset(w * 0.5f, h - 42f)

        // 1. Expanding translucent liquid-glass lens droplet rising from the bottom dock
        val dropletRadius = maxRadius * (0.12f + p * 0.92f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.22f * envelope),
                    Color.White.copy(alpha = 0.16f * envelope),
                    accentColor.copy(alpha = 0.06f * envelope),
                    Color.Transparent
                ),
                center = origin,
                radius = dropletRadius.coerceAtLeast(1f)
            ),
            radius = dropletRadius,
            center = origin
        )

        // 2. Refracted concentric glass rim arcs (liquid surface tension feel)
        val ring1 = maxRadius * (0.10f + p * 0.85f)
        val ring2 = maxRadius * (0.04f + p * 0.68f)
        drawCircle(
            color = Color.White.copy(alpha = 0.44f * envelope),
            radius = ring1,
            center = origin,
            style = Stroke(width = (3.5f - p * 2.2f).coerceAtLeast(0.8f) * density)
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.36f * envelope),
            radius = ring2,
            center = origin,
            style = Stroke(width = (2.2f - p * 1.2f).coerceAtLeast(0.6f) * density)
        )

        // 3. Diagonal prismatic glass specular sheen sweeping across the screen
        val sweepX = (-w * 0.55f) + (w * 2.1f * p)
        val bandWidth = w * 0.34f
        rotate(degrees = -18f, pivot = Offset(w / 2f, h / 2f)) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF38BDF8).copy(alpha = 0.12f * envelope),
                        Color.White.copy(alpha = 0.26f * envelope),
                        accentColor.copy(alpha = 0.14f * envelope),
                        Color.Transparent
                    ),
                    startX = sweepX,
                    endX = sweepX + bandWidth
                ),
                topLeft = Offset(sweepX, -h * 0.35f),
                size = Size(bandWidth, h * 1.7f)
            )
        }

        // 4. Delicate curved caustic meniscus shimmer near the bottom dock rim
        val waveY = h - (h * (0.05f + p * 0.24f))
        val wavePath = Path().apply {
            moveTo(0f, waveY + 18f)
            cubicTo(
                w * 0.28f, waveY - 26f * envelope,
                w * 0.72f, waveY + 28f * envelope,
                w, waveY - 12f
            )
        }
        drawPath(
            path = wavePath,
            color = Color.White.copy(alpha = 0.38f * envelope),
            style = Stroke(width = 2.0f * density, cap = StrokeCap.Round)
        )
    }
}
