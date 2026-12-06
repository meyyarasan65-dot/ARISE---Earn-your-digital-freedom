package com.arise.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Shared animation timing, easing, and spring constants so motion across ARISE
 * feels consistent, crisp, and battery-friendly.
 */
object AriseMotion {
    // Standard UI feedback windows (150 - 600 ms target)
    const val DURATION_INSTANT_MS = 120
    const val DURATION_QUICK_MS = 180
    const val DURATION_STANDARD_MS = 320
    const val DURATION_EMPHASIS_MS = 480
    const val DURATION_CELEBRATION_MS = 600

    // Longer dedicated sequences (app launch and level-up)
    const val DURATION_AWAKENING_MS = 1350
    const val DURATION_SYSTEM_INIT_MS = 950
    const val DURATION_LEVEL_UP_MS = 1400

    // Easing curves
    val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val EaseInOut = FastOutSlowInEasing
    val EaseLinear = LinearEasing

    // Reusable animation specs
    fun <T> quickTween() = tween<T>(durationMillis = DURATION_QUICK_MS, easing = EaseOutExpo)
    fun <T> standardTween() = tween<T>(durationMillis = DURATION_STANDARD_MS, easing = EaseInOut)
    fun <T> emphasisTween() = tween<T>(durationMillis = DURATION_EMPHASIS_MS, easing = EaseOutExpo)

    fun <T> crispSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
}
