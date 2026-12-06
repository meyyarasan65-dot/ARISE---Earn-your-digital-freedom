package com.arise.app.ui.animation.productivity

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.ui.animation.common.ariseGlow
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay

/**
 * Reusable Blue circular progress timer drawn on Canvas for active Focus & Study sessions.
 */
@Composable
fun FocusCircularTimerRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    strokeWidth: Dp = 8.dp,
    content: @Composable () -> Unit
) {
    val motion = rememberMotionConfig()
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (motion.allowMotion) AriseMotion.standardTween() else tween(0),
        label = "focus_ring_progress"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Inactive Grey track
            drawArc(
                color = AriseColors.AriseGrey.copy(alpha = 0.25f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Focus Blue active arc
            drawArc(
                color = AriseColors.AriseBlue,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/**
 * Priority 5: Focus Mode Activation animation.
 * Sweeps a Blue circular timer ring on a calm dark backdrop, displays "FOCUS MODE ACTIVATED.",
 * and invokes `onFinished()`.
 */
@Composable
fun FocusModeAnimation(
    durationMinutes: Int,
    isStudyMode: Boolean,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val ringSweep = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible, durationMinutes, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            ringSweep.snapTo(1f)
            textAlpha.snapTo(1f)
            delay(300L)
            onFinished()
            return@LaunchedEffect
        }

        ringSweep.snapTo(0f)
        textAlpha.snapTo(0f)
        ringSweep.animateTo(1f, tween(460, easing = AriseMotion.EaseOutExpo))
        textAlpha.animateTo(1f, tween(220, easing = AriseMotion.EaseInOut))
        delay(320L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(AriseMotion.quickTween()),
        exit = fadeOut(AriseMotion.standardTween())
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.90f))
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .ariseGlow(AriseColors.AriseBlue, alpha = 0.28f * ringSweep.value),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 7.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        drawCircle(
                            color = AriseColors.AriseGrey.copy(alpha = 0.24f),
                            style = Stroke(width = strokePx)
                        )
                        drawArc(
                            color = AriseColors.AriseBlue,
                            startAngle = -90f,
                            sweepAngle = 360f * ringSweep.value,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${durationMinutes}M",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = AriseColors.AriseBlue
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = if (isStudyMode) "STUDY MODE ACTIVATED." else "FOCUS MODE ACTIVATED.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = AriseColors.AriseBlue,
                    modifier = Modifier.graphicsLayer { alpha = textAlpha.value }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Deep work timer locked in",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.graphicsLayer { alpha = textAlpha.value }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FocusModeAnimationPreview() {
    AriseTheme(darkTheme = true) {
        FocusModeAnimation(
            durationMinutes = 25,
            isStudyMode = true,
            visible = true,
            onFinished = {}
        )
    }
}
