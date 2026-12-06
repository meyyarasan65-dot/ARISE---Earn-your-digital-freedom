package com.arise.app.ui.animation.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.arise.app.ui.theme.AriseMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val MAX_PARTICLES = 24

@Immutable
private data class ParticleSpec(
    val angleRad: Float,
    val speedNorm: Float,
    val radiusPx: Float,
    val color: Color,
    val wobblePhase: Float
)

/**
 * Lightweight, strictly capped, event-triggered Canvas particle burst.
 * Automatically clears particle specs once finished and skips entirely under battery-saver
 * or reduced-motion settings.
 */
@Composable
fun ParticleBurstCanvas(
    active: Boolean,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    particleCount: Int = 18,
    durationMs: Int = AriseMotion.DURATION_CELEBRATION_MS,
    upwardBias: Boolean = false
) {
    val motion = rememberMotionConfig()
    if (!active || !motion.allowParticles || colors.isEmpty()) return

    val cappedCount = particleCount.coerceIn(1, MAX_PARTICLES)
    val progress = remember { Animatable(0f) }
    var particles by remember { mutableStateOf<List<ParticleSpec>>(emptyList()) }

    LaunchedEffect(active) {
        val rng = Random(System.nanoTime())
        particles = List(cappedCount) { idx ->
            val baseAngle = if (upwardBias) {
                (-PI * 0.85 + (PI * 0.7 * idx / cappedCount.coerceAtLeast(1))).toFloat()
            } else {
                ((2.0 * PI * idx) / cappedCount + rng.nextFloat() * 0.35f).toFloat()
            }
            ParticleSpec(
                angleRad = baseAngle,
                speedNorm = 0.55f + rng.nextFloat() * 0.45f,
                radiusPx = 3f + rng.nextFloat() * 4.5f,
                color = colors[idx % colors.size],
                wobblePhase = rng.nextFloat() * 6.28f
            )
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = AriseMotion.EaseOutExpo)
        )
        // Clean up allocated particle objects as soon as the burst finishes
        particles = emptyList()
    }

    if (particles.isEmpty()) return

    Canvas(modifier = modifier) {
        val t = progress.value
        val alpha = (1f - t).coerceIn(0f, 1f)
        if (alpha <= 0.01f) return@Canvas

        val center = Offset(size.width / 2f, size.height / 2f)
        val maxDistance = size.minDimension * 0.46f
        particles.forEach { p ->
            val distance = maxDistance * p.speedNorm * t
            val x = center.x + cos(p.angleRad) * distance + sin(t * 6f + p.wobblePhase) * 4f
            val y = center.y + sin(p.angleRad) * distance
            val shrink = (1f - t * 0.45f).coerceAtLeast(0.25f)
            drawCircle(
                color = p.color.copy(alpha = alpha * 0.9f),
                radius = p.radiusPx * shrink,
                center = Offset(x, y)
            )
        }
    }
}

/**
 * Directional particle stream flowing horizontally/upward from start to an end wallet point.
 */
@Composable
fun ParticleStreamCanvas(
    active: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    particleCount: Int = 14,
    durationMs: Int = AriseMotion.DURATION_CELEBRATION_MS
) {
    val motion = rememberMotionConfig()
    if (!active || !motion.allowParticles) return

    val cappedCount = particleCount.coerceIn(1, MAX_PARTICLES)
    val progress = remember { Animatable(0f) }
    var offsets by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    LaunchedEffect(active) {
        val rng = Random(System.nanoTime())
        offsets = List(cappedCount) { idx ->
            val stagger = (idx.toFloat() / cappedCount) * 0.4f
            val arc = (rng.nextFloat() - 0.5f) * 0.55f
            stagger to arc
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = AriseMotion.EaseInOut)
        )
        offsets = emptyList()
    }

    if (offsets.isEmpty()) return

    Canvas(modifier = modifier) {
        val globalT = progress.value
        val start = Offset(size.width * 0.16f, size.height * 0.76f)
        val end = Offset(size.width * 0.82f, size.height * 0.24f)

        offsets.forEachIndexed { idx, (stagger, arcOffset) ->
            val localT = ((globalT - stagger) / (1f - stagger)).coerceIn(0f, 1f)
            if (localT <= 0f || localT >= 1f) return@forEachIndexed
            val alpha = sin(localT * PI).toFloat().coerceIn(0f, 1f)
            val baseX = start.x + (end.x - start.x) * localT
            val baseY = start.y + (end.y - start.y) * localT
            val curveLift = sin(localT * PI).toFloat() * size.height * arcOffset
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = 4f + (idx % 3) * 1.5f,
                center = Offset(baseX, baseY + curveLift)
            )
        }
    }
}
