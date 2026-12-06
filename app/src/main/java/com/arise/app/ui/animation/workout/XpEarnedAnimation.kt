package com.arise.app.ui.animation.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.ui.animation.common.ParticleBurstCanvas
import com.arise.app.ui.animation.common.ariseGlow
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Priority 3 (Signature): XP Earned animation.
 * Combines floating "+N XP" text moving upward while fading out, a smooth Canvas XP bar fill
 * from `progressBefore` to `progressAfter`, and a subtle Violet particle burst.
 */
@Composable
fun XpEarnedAnimation(
    amount: Int,
    progressBefore: Float,
    progressAfter: Float,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val safeStart = progressBefore.coerceIn(0f, 1f)
    val safeEnd = progressAfter.coerceIn(0f, 1f)

    val floatProgress = remember { Animatable(0f) }
    val barProgress = remember { Animatable(safeStart) }

    LaunchedEffect(visible, amount, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            floatProgress.snapTo(0.4f)
            barProgress.snapTo(safeEnd)
            delay(360L)
            onFinished()
            return@LaunchedEffect
        }

        floatProgress.snapTo(0f)
        barProgress.snapTo(safeStart)

        val floatJob = launch {
            floatProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 820, easing = AriseMotion.EaseOutExpo)
            )
        }
        val barJob = launch {
            delay(100L)
            barProgress.animateTo(
                targetValue = safeEnd,
                animationSpec = tween(durationMillis = 560, easing = AriseMotion.EaseOutExpo)
            )
        }
        floatJob.join()
        barJob.join()
        delay(180L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(AriseMotion.quickTween()),
        exit = fadeOut(AriseMotion.quickTween())
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.65f))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(260.dp),
                contentAlignment = Alignment.Center
            ) {
                ParticleBurstCanvas(
                    active = visible,
                    colors = listOf(AriseColors.AriseViolet, Color.White),
                    particleCount = 18,
                    durationMs = 640,
                    upwardBias = true,
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    color = AriseColors.AriseCardDark,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .widthIn(min = 240.dp, max = 300.dp)
                        .ariseGlow(AriseColors.AriseViolet, alpha = 0.25f)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val t = floatProgress.value
                        val xpAlpha = when {
                            t < 0.2f -> (t / 0.2f).coerceIn(0f, 1f)
                            t > 0.72f -> (1f - (t - 0.72f) / 0.28f).coerceIn(0f, 1f)
                            else -> 1f
                        }
                        Text(
                            text = "+$amount XP",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            ),
                            color = AriseColors.AriseViolet,
                            modifier = Modifier.graphicsLayer {
                                translationY = -(28.dp.toPx() * t)
                                alpha = xpAlpha
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "EXPERIENCE GAINED",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                        ) {
                            val corner = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = AriseColors.AriseCardElevatedDark,
                                cornerRadius = corner
                            )
                            val fillWidth = size.width * barProgress.value.coerceIn(0f, 1f)
                            if (fillWidth > 0f) {
                                drawRoundRect(
                                    color = AriseColors.AriseViolet,
                                    topLeft = Offset.Zero,
                                    size = Size(fillWidth, size.height),
                                    cornerRadius = corner
                                )
                                // Leading crisp spark on progress bar tip
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.9f),
                                    radius = size.height * 0.48f,
                                    center = Offset(fillWidth, size.height / 2f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun XpEarnedAnimationPreview() {
    AriseTheme(darkTheme = true) {
        XpEarnedAnimation(
            amount = 50,
            progressBefore = 0.35f,
            progressAfter = 0.68f,
            visible = true,
            onFinished = {}
        )
    }
}
