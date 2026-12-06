package com.arise.app.ui.animation.gamification

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.ui.animation.common.AnimatedCounter
import com.arise.app.ui.animation.common.ariseGlow
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay

/**
 * Priority 9c: Daily Streak flame ignition animation in AriseLime.
 */
@Composable
fun StreakFlameAnimation(
    streakDays: Int,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val ignition = remember { Animatable(0f) }
    var displayDays by remember(visible, streakDays) {
        mutableIntStateOf((streakDays - 1).coerceAtLeast(0))
    }

    LaunchedEffect(visible, streakDays, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            ignition.snapTo(1f)
            displayDays = streakDays
            delay(360L)
            onFinished()
            return@LaunchedEffect
        }

        ignition.snapTo(0f)
        displayDays = (streakDays - 1).coerceAtLeast(0)
        ignition.animateTo(1f, tween(380, easing = AriseMotion.EaseOutExpo))
        displayDays = streakDays
        delay(520L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(AriseMotion.quickTween()),
        exit = fadeOut(AriseMotion.standardTween())
    ) {
        Surface(
            color = AriseColors.AriseCardDark,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .ariseGlow(AriseColors.AriseLime, alpha = 0.25f * ignition.value)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(40.dp)
                        .graphicsLayer {
                            val s = 0.65f + 0.35f * ignition.value
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    val outerFlame = Path().apply {
                        moveTo(size.width * 0.50f, size.height * 0.08f)
                        cubicTo(
                            size.width * 0.78f, size.height * 0.34f,
                            size.width * 0.88f, size.height * 0.70f,
                            size.width * 0.50f, size.height * 0.94f
                        )
                        cubicTo(
                            size.width * 0.12f, size.height * 0.70f,
                            size.width * 0.22f, size.height * 0.34f,
                            size.width * 0.50f, size.height * 0.08f
                        )
                        close()
                    }
                    drawPath(
                        path = outerFlame,
                        color = AriseColors.AriseLime.copy(alpha = 0.9f * ignition.value)
                    )
                    val innerCore = Path().apply {
                        moveTo(size.width * 0.50f, size.height * 0.42f)
                        cubicTo(
                            size.width * 0.65f, size.height * 0.56f,
                            size.width * 0.66f, size.height * 0.76f,
                            size.width * 0.50f, size.height * 0.88f
                        )
                        cubicTo(
                            size.width * 0.34f, size.height * 0.76f,
                            size.width * 0.35f, size.height * 0.56f,
                            size.width * 0.50f, size.height * 0.42f
                        )
                        close()
                    }
                    drawPath(
                        path = innerCore,
                        color = Color.White.copy(alpha = 0.88f * ignition.value)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "DAILY STREAK ACTIVE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = AriseColors.AriseLime
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    AnimatedCounter(
                        targetValue = displayDays,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        formatter = { "$it Day(s)" }
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StreakFlameAnimationPreview() {
    AriseTheme(darkTheme = true) {
        StreakFlameAnimation(streakDays = 7, visible = true, onFinished = {})
    }
}
