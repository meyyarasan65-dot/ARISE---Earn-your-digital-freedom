package com.arise.app.ui.animation.launch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.R
import com.arise.app.ui.animation.common.ariseGlow
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Priority 1a: ARISE Awakening launch sequence.
 * Sequence: dark canvas -> emblem reveal with violet glow -> lime & blue orbital arcs
 * -> title -> tagline -> smooth exit callback.
 */
@Composable
fun AwakeningAnimation(
    visible: Boolean,
    title: String = "ARISE",
    tagline: String = "EARN YOUR DIGITAL FREEDOM.",
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val emblemReveal = remember { Animatable(0f) }
    val energyArcProgress = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val taglineAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            emblemReveal.snapTo(1f)
            energyArcProgress.snapTo(1f)
            titleAlpha.snapTo(1f)
            taglineAlpha.snapTo(1f)
            delay(320L)
            onFinished()
            return@LaunchedEffect
        }

        emblemReveal.snapTo(0f)
        energyArcProgress.snapTo(0f)
        titleAlpha.snapTo(0f)
        taglineAlpha.snapTo(0f)

        // Stage 1-2: Reveal emblem + subtle orbital lime & blue energy arcs
        val step1 = launch {
            emblemReveal.animateTo(
                1f,
                tween(durationMillis = 520, easing = AriseMotion.EaseOutExpo)
            )
        }
        val step2 = launch {
            delay(140L)
            energyArcProgress.animateTo(
                1f,
                tween(durationMillis = 560, easing = AriseMotion.EaseOutExpo)
            )
        }
        step1.join()
        step2.join()

        // Stage 3-4: Fade in ARISE title, then tagline
        titleAlpha.animateTo(1f, tween(durationMillis = 220, easing = AriseMotion.EaseInOut))
        taglineAlpha.animateTo(1f, tween(durationMillis = 240, easing = AriseMotion.EaseInOut))
        delay(260L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(AriseMotion.DURATION_INSTANT_MS)),
        exit = fadeOut(tween(AriseMotion.DURATION_STANDARD_MS))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AriseColors.AriseVoidBlack)
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (motion.allowParticles) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val arcT = energyArcProgress.value
                            if (arcT > 0.01f) {
                                val arcAlpha = (1f - arcT * 0.25f) * 0.65f
                                val strokePx = 3.5.dp.toPx()
                                val inset = 12.dp.toPx()
                                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                                val topLeft = Offset(inset, inset)

                                // Lime upper-left workout energy sweep
                                drawArc(
                                    color = AriseColors.AriseLime.copy(alpha = arcAlpha),
                                    startAngle = 200f,
                                    sweepAngle = 115f * arcT,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                                // Blue lower-right focus energy sweep
                                drawArc(
                                    color = AriseColors.AriseBlue.copy(alpha = arcAlpha),
                                    startAngle = 20f,
                                    sweepAngle = 115f * arcT,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }

                    Image(
                        painter = painterResource(id = R.drawable.arise_emblem),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(220.dp)
                            .ariseGlow(
                                color = AriseColors.AriseViolet,
                                alpha = 0.34f * emblemReveal.value,
                                radiusPadding = 28.dp
                            )
                            .graphicsLayer {
                                val t = emblemReveal.value
                                alpha = t
                                val scale = 0.88f + 0.12f * t
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 6.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    modifier = Modifier.graphicsLayer { alpha = titleAlpha.value }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = tagline,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                    color = AriseColors.AriseGrey,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { alpha = taglineAlpha.value }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AwakeningAnimationPreview() {
    AriseTheme(darkTheme = true) {
        AwakeningAnimation(visible = true, onFinished = {})
    }
}
