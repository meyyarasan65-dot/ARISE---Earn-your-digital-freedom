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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * Priority 4 (Signature): Level Up celebration sequence.
 * Sequence: darken background -> expanding Violet energy ring -> reveal new level number
 * -> "LEVEL UP!" headline + subtle Violet aura -> `onFinished()`.
 */
@Composable
fun LevelUpAnimation(
    newLevel: Int,
    rankTitle: String,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val backdropAlpha = remember { Animatable(0f) }
    val ringProgress = remember { Animatable(0f) }
    val levelScale = remember { Animatable(0.4f) }
    val glowAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible, newLevel, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            backdropAlpha.snapTo(0.92f)
            ringProgress.snapTo(1f)
            levelScale.snapTo(1f)
            glowAlpha.snapTo(0.32f)
            delay(480L)
            onFinished()
            return@LaunchedEffect
        }

        backdropAlpha.snapTo(0f)
        ringProgress.snapTo(0f)
        levelScale.snapTo(0.4f)
        glowAlpha.snapTo(0f)

        // 1. Briefly darken background
        backdropAlpha.animateTo(0.94f, tween(200, easing = AriseMotion.EaseInOut))

        // 2. Expanding violet energy ring + level badge spring reveal
        val ringJob = launch {
            ringProgress.animateTo(1f, tween(760, easing = AriseMotion.EaseOutExpo))
        }
        val levelJob = launch {
            delay(180L)
            levelScale.animateTo(1f, AriseMotion.crispSpring())
        }
        ringJob.join()
        levelJob.join()

        // 3. Finish with subtle violet glow
        glowAlpha.animateTo(0.35f, tween(280, easing = AriseMotion.EaseInOut))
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
                .background(AriseColors.AriseVoidBlack.copy(alpha = backdropAlpha.value))
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(300.dp),
                contentAlignment = Alignment.Center
            ) {
                if (motion.allowMotion) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val t = ringProgress.value
                        if (t > 0.01f && t < 1f) {
                            val ringAlpha = (1f - t).coerceIn(0f, 1f)
                            val radius = (size.minDimension * 0.48f) * t
                            drawCircle(
                                color = AriseColors.AriseViolet.copy(alpha = ringAlpha * 0.9f),
                                radius = radius,
                                style = Stroke(width = (8.dp * (1f - t * 0.6f)).toPx())
                            )
                        }
                    }
                }

                ParticleBurstCanvas(
                    active = visible,
                    colors = listOf(AriseColors.AriseViolet, Color.White),
                    particleCount = 22,
                    durationMs = 800,
                    modifier = Modifier.fillMaxSize()
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .ariseGlow(
                            color = AriseColors.AriseViolet,
                            alpha = glowAlpha.value.coerceAtLeast(0.18f),
                            radiusPadding = 32.dp
                        )
                        .graphicsLayer {
                            val s = levelScale.value
                            scaleX = s
                            scaleY = s
                            alpha = ((s - 0.4f) / 0.6f).coerceIn(0f, 1f)
                        }
                ) {
                    Text(
                        text = "LEVEL UP!",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 3.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = AriseColors.AriseViolet
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$newLevel",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 64.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = rankTitle.uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 2.sp),
                        color = AriseColors.AriseViolet
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LevelUpAnimationPreview() {
    AriseTheme(darkTheme = true) {
        LevelUpAnimation(
            newLevel = 3,
            rankTitle = "Disciplined",
            visible = true,
            onFinished = {}
        )
    }
}
