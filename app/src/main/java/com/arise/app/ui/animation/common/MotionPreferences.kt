package com.arise.app.ui.animation.common

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Snapshot of accessibility, battery-saver, and visibility constraints that every ARISE
 * animation checks before starting or drawing decorative motion.
 */
@Immutable
data class MotionConfig(
    val reduceMotion: Boolean = false,
    val batterySaverActive: Boolean = false,
    val isScreenVisible: Boolean = true
) {
    /** Decorative particles are skipped on battery saver, reduced motion, or hidden screens. */
    val allowParticles: Boolean
        get() = isScreenVisible && !reduceMotion && !batterySaverActive

    /** Full motion runs only when visible and system animator scale is non-zero. */
    val allowMotion: Boolean
        get() = isScreenVisible && !reduceMotion
}

/**
 * Observes Android system reduced-motion setting, battery-saver state, and Compose lifecycle
 * visibility so animations automatically stop or fall back to instant fades when appropriate.
 */
@Composable
fun rememberMotionConfig(): MotionConfig {
    val isPreview = LocalInspectionMode.current
    if (isPreview) {
        return remember { MotionConfig(reduceMotion = false, batterySaverActive = false, isScreenVisible = true) }
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var config by remember { mutableStateOf(readSystemMotionConfig(context, isVisible = true)) }

    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val visible = when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> config.isScreenVisible
            }
            config = readSystemMotionConfig(context, isVisible = visible)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    return config
}

private fun readSystemMotionConfig(context: Context, isVisible: Boolean): MotionConfig {
    val animatorScale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)

    val powerSave = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }.getOrDefault(false)

    return MotionConfig(
        reduceMotion = animatorScale <= 0f,
        batterySaverActive = powerSave,
        isScreenVisible = isVisible
    )
}
