package com.arise.app.ui.animation.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Draws a subtle radial ambient glow strictly BEHIND composable content so foreground
 * typography remains crisp and high-contrast at all times.
 */
fun Modifier.ariseGlow(
    color: Color,
    alpha: Float = 0.28f,
    radiusPadding: Dp = 20.dp
): Modifier {
    if (alpha <= 0.01f) return this
    val clamped = alpha.coerceIn(0f, 0.55f)
    return drawBehind {
        val extraPx = radiusPadding.toPx()
        val radius = (size.maxDimension * 0.55f) + extraPx
        if (radius > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = clamped),
                        color.copy(alpha = clamped * 0.35f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = radius
                ),
                radius = radius,
                center = Offset(size.width / 2f, size.height / 2f)
            )
        }
    }
}
