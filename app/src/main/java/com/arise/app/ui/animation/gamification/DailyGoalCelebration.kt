package com.arise.app.ui.animation.gamification

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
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

/**
 * Priority 9g: Daily Goal Achieved celebration using dual AriseLime + AriseViolet particles.
 */
@Composable
fun DailyGoalCelebration(
    goalTitle: String,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val scaleAnim = remember { Animatable(0.8f) }

    LaunchedEffect(visible, goalTitle, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            scaleAnim.snapTo(1f)
            delay(380L)
            onFinished()
            return@LaunchedEffect
        }

        scaleAnim.snapTo(0.8f)
        scaleAnim.animateTo(1f, AriseMotion.crispSpring())
        delay(640L)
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
                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.72f))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(290.dp),
                contentAlignment = Alignment.Center
            ) {
                ParticleBurstCanvas(
                    active = visible,
                    colors = listOf(AriseColors.AriseLime, AriseColors.AriseViolet),
                    particleCount = 22,
                    durationMs = 700,
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    color = AriseColors.AriseCardDark,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, AriseColors.AriseLime),
                    modifier = Modifier
                        .widthIn(min = 240.dp, max = 310.dp)
                        .ariseGlow(AriseColors.AriseViolet, alpha = 0.28f)
                        .graphicsLayer {
                            val s = scaleAnim.value
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "DAILY GOAL ACHIEVED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.8.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AriseColors.AriseLime
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = goalTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DailyGoalCelebrationPreview() {
    AriseTheme(darkTheme = true) {
        DailyGoalCelebration(goalTitle = "100 / 100 Daily Score", visible = true, onFinished = {})
    }
}
