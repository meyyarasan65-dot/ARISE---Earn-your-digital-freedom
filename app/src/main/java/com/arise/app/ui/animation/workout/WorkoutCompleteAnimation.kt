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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * Priority 2: Workout Completed celebration sequence.
 * Steps: expanding Lime circle -> self-drawing checkmark -> confirmation text
 * -> animated XP counter -> smooth progress bar fill -> `onFinished()`.
 */
@Composable
fun WorkoutCompleteAnimation(
    workoutTitle: String,
    xpGained: Int,
    progressAfter: Float,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val circleScale = remember { Animatable(0f) }
    val checkProgress = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val barProgress = remember { Animatable(0f) }
    var displayedXp by remember(visible) { mutableIntStateOf(0) }

    LaunchedEffect(visible, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            circleScale.snapTo(1f)
            checkProgress.snapTo(1f)
            textAlpha.snapTo(1f)
            barProgress.snapTo(progressAfter.coerceIn(0f, 1f))
            displayedXp = xpGained
            delay(450L)
            onFinished()
            return@LaunchedEffect
        }

        circleScale.snapTo(0f)
        checkProgress.snapTo(0f)
        textAlpha.snapTo(0f)
        barProgress.snapTo(0f)
        displayedXp = 0

        circleScale.animateTo(1f, AriseMotion.crispSpring())
        checkProgress.animateTo(1f, tween(280, easing = AriseMotion.EaseOutExpo))
        textAlpha.animateTo(1f, tween(200, easing = AriseMotion.EaseInOut))
        displayedXp = xpGained
        barProgress.animateTo(
            progressAfter.coerceIn(0f, 1f),
            tween(380, easing = AriseMotion.EaseOutExpo)
        )
        delay(500L)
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
                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.92f))
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 320.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(110.dp)
                        .ariseGlow(AriseColors.AriseLime, alpha = 0.28f * circleScale.value)
                ) {
                    val radius = (size.minDimension / 2f) * circleScale.value
                    drawCircle(
                        color = AriseColors.AriseLime,
                        radius = radius
                    )
                    if (checkProgress.value > 0.01f) {
                        val fullPath = Path().apply {
                            moveTo(size.width * 0.28f, size.height * 0.52f)
                            lineTo(size.width * 0.44f, size.height * 0.68f)
                            lineTo(size.width * 0.74f, size.height * 0.34f)
                        }
                        val segment = Path()
                        val measure = PathMeasure().apply { setPath(fullPath, false) }
                        measure.getSegment(0f, measure.length * checkProgress.value, segment, true)
                        drawPath(
                            path = segment,
                            color = AriseColors.AriseOnLime,
                            style = Stroke(
                                width = 6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "WORKOUT COMPLETED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = AriseColors.AriseLime,
                    modifier = Modifier.graphicsLayer { alpha = textAlpha.value }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = workoutTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { alpha = textAlpha.value }
                )

                Spacer(modifier = Modifier.height(14.dp))

                AnimatedCounter(
                    targetValue = displayedXp,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = AriseColors.AriseViolet,
                    formatter = { "+$it XP" },
                    modifier = Modifier.graphicsLayer { alpha = textAlpha.value }
                )

                Spacer(modifier = Modifier.height(14.dp))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .graphicsLayer { alpha = textAlpha.value }
                ) {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = AriseColors.AriseCardElevatedDark,
                        cornerRadius = corner
                    )
                    val w = size.width * barProgress.value.coerceIn(0f, 1f)
                    if (w > 0f) {
                        drawRoundRect(
                            color = AriseColors.AriseLime,
                            topLeft = Offset.Zero,
                            size = Size(w, size.height),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutCompleteAnimationPreview() {
    AriseTheme(darkTheme = true) {
        WorkoutCompleteAnimation(
            workoutTitle = "Upper Body Push",
            xpGained = 145,
            progressAfter = 0.72f,
            visible = true,
            onFinished = {}
        )
    }
}
