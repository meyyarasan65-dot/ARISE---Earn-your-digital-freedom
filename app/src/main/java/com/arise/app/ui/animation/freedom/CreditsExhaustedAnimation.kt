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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.R
import com.arise.app.ui.animation.common.AnimatedCounter
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay

/**
 * Priority 8: Credits Exhausted animation.
 * Rolls the remaining credit counter down to 0, pulses a brief AriseRed warning ring, displays
 * "TIME'S UP.", and invokes `onFinished()` to hand control to the ARISE blocking screen.
 */
@Composable
fun CreditsExhaustedAnimation(
    startMinutes: Int,
    appName: String,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    var countMinutes by remember(visible, startMinutes) {
        mutableIntStateOf(startMinutes.coerceAtLeast(1))
    }
    val warningPulse = remember { Animatable(0f) }

    LaunchedEffect(visible, startMinutes, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            countMinutes = 0
            warningPulse.snapTo(1f)
            delay(280L)
            onFinished()
            return@LaunchedEffect
        }

        countMinutes = startMinutes.coerceAtLeast(1)
        warningPulse.snapTo(0f)
        delay(120L)
        countMinutes = 0
        warningPulse.animateTo(1f, tween(380, easing = AriseMotion.EaseOutExpo))
        delay(380L)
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
                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.94f))
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val t = warningPulse.value
                        if (t > 0.01f) {
                            drawCircle(
                                color = AriseColors.AriseRed.copy(alpha = (1f - t * 0.65f) * 0.85f),
                                radius = (size.minDimension * 0.45f) * t,
                                style = Stroke(width = 4.dp.toPx())
                            )
                        }
                    }
                    Icon(
                        painter = painterResource(id = R.drawable.ic_warning),
                        contentDescription = "Credits exhausted",
                        tint = AriseColors.AriseRed,
                        modifier = Modifier.size(46.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedCounter(
                    targetValue = countMinutes,
                    style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                    color = AriseColors.AriseRed,
                    formatter = { "${it}m" }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "TIME'S UP.",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 2.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = AriseColors.AriseRed,
                    modifier = Modifier.graphicsLayer { alpha = warningPulse.value.coerceAtLeast(0.4f) }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "$appName paused until you earn more freedom",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CreditsExhaustedAnimationPreview() {
    AriseTheme(darkTheme = true) {
        CreditsExhaustedAnimation(
            startMinutes = 5,
            appName = "Instagram",
            visible = true,
            onFinished = {}
        )
    }
}
