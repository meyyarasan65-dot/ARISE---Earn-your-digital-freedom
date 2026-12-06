package com.arise.app.ui.animation.freedom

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * Priority 7 (Signature): App Unlocked animation.
 * Draws a digital padlock lifting open on Canvas accompanied by a subtle Lime light wave
 * and "DIGITAL FREEDOM UNLOCKED." confirmation before calling `onFinished()`.
 */
@Composable
fun AppUnlockedAnimation(
    appName: String,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val shackleLift = remember { Animatable(0f) }
    val lightRing = remember { Animatable(0f) }
    val labelAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible, appName, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            shackleLift.snapTo(1f)
            lightRing.snapTo(1f)
            labelAlpha.snapTo(1f)
            delay(360L)
            onFinished()
            return@LaunchedEffect
        }

        shackleLift.snapTo(0f)
        lightRing.snapTo(0f)
        labelAlpha.snapTo(0f)

        val lockJob = launch {
            shackleLift.animateTo(1f, tween(420, easing = AriseMotion.EaseOutExpo))
        }
        val ringJob = launch {
            delay(120L)
            lightRing.animateTo(1f, tween(520, easing = AriseMotion.EaseOutExpo))
        }
        lockJob.join()
        ringJob.join()

        labelAlpha.animateTo(1f, tween(200, easing = AriseMotion.EaseInOut))
        delay(420L)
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
            Box(
                modifier = Modifier.size(280.dp),
                contentAlignment = Alignment.Center
            ) {
                ParticleBurstCanvas(
                    active = visible,
                    colors = listOf(AriseColors.AriseLime, Color.White),
                    particleCount = 16,
                    durationMs = 600,
                    modifier = Modifier.fillMaxSize()
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(130.dp)
                            .ariseGlow(AriseColors.AriseLime, alpha = 0.32f * shackleLift.value),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val ringT = lightRing.value
                            if (ringT > 0.01f && ringT < 1f) {
                                drawCircle(
                                    color = AriseColors.AriseLime.copy(alpha = (1f - ringT) * 0.7f),
                                    radius = (size.minDimension * 0.48f) * ringT,
                                    style = Stroke(width = 4.dp.toPx())
                                )
                            }

                            val liftPx = 12.dp.toPx() * shackleLift.value
                            val bodyW = size.width * 0.44f
                            val bodyH = size.height * 0.34f
                            val bodyLeft = (size.width - bodyW) / 2f
                            val bodyTop = size.height * 0.48f

                            // Shackle lifts cleanly upward when unlocked
                            val shackleW = bodyW * 0.62f
                            val shackleLeft = (size.width - shackleW) / 2f
                            val shackleBottom = bodyTop + 2.dp.toPx() - liftPx
                            val shackleTop = shackleBottom - bodyH * 0.68f
                            val shacklePath = Path().apply {
                                moveTo(shackleLeft, shackleBottom)
                                lineTo(shackleLeft, shackleTop + shackleW / 2f)
                                arcTo(
                                    rect = androidx.compose.ui.geometry.Rect(
                                        left = shackleLeft,
                                        top = shackleTop,
                                        right = shackleLeft + shackleW,
                                        bottom = shackleTop + shackleW
                                    ),
                                    startAngleDegrees = 180f,
                                    sweepAngleDegrees = 180f,
                                    forceMoveTo = false
                                )
                                // Right leg stays shorter once unlocked to visually open
                                lineTo(
                                    shackleLeft + shackleW,
                                    shackleBottom - (8.dp.toPx() * shackleLift.value)
                                )
                            }
                            drawPath(
                                path = shacklePath,
                                color = AriseColors.AriseLime,
                                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Padlock body
                            drawRoundRect(
                                color = AriseColors.AriseLime,
                                topLeft = Offset(bodyLeft, bodyTop),
                                size = Size(bodyW, bodyH),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )

                            // Keyhole cut
                            drawCircle(
                                color = AriseColors.AriseOnLime,
                                radius = 4.dp.toPx(),
                                center = Offset(size.width / 2f, bodyTop + bodyH * 0.48f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "DIGITAL FREEDOM UNLOCKED.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = AriseColors.AriseLime,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer { alpha = labelAlpha.value }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = appName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer { alpha = labelAlpha.value }
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AppUnlockedAnimationPreview() {
    AriseTheme(darkTheme = true) {
        AppUnlockedAnimation(
            appName = "YouTube",
            visible = true,
            onFinished = {}
        )
    }
}
