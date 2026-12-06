package com.arise.app.ui.animation.gamification

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.ui.animation.common.ariseGlow
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay

/**
 * Priority 9e: New Rank emblem reveal in AriseViolet.
 */
@Composable
fun RankEmblemAnimation(
    rankTitle: String,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val reveal = remember { Animatable(0f) }

    LaunchedEffect(visible, rankTitle, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            reveal.snapTo(1f)
            delay(360L)
            onFinished()
            return@LaunchedEffect
        }

        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(480, easing = AriseMotion.EaseOutExpo))
        delay(500L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(AriseMotion.quickTween()),
        exit = fadeOut(AriseMotion.standardTween())
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .ariseGlow(AriseColors.AriseViolet, alpha = 0.34f * reveal.value),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = 0.72f + 0.28f * reveal.value
                            scaleX = s
                            scaleY = s
                            alpha = reveal.value
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    // Hexagonal rank shield
                    val hex = Path().apply {
                        moveTo(w * 0.50f, h * 0.08f)
                        lineTo(w * 0.88f, h * 0.30f)
                        lineTo(w * 0.88f, h * 0.70f)
                        lineTo(w * 0.50f, h * 0.92f)
                        lineTo(w * 0.12f, h * 0.70f)
                        lineTo(w * 0.12f, h * 0.30f)
                        close()
                    }
                    drawPath(
                        path = hex,
                        color = AriseColors.AriseCardDark
                    )
                    drawPath(
                        path = hex,
                        color = AriseColors.AriseViolet,
                        style = Stroke(width = 4.dp.toPx(), join = StrokeJoin.Round)
                    )
                    // Twin ARISE rank chevrons inside shield
                    val chevron1 = Path().apply {
                        moveTo(w * 0.32f, h * 0.48f)
                        lineTo(w * 0.50f, h * 0.34f)
                        lineTo(w * 0.68f, h * 0.48f)
                    }
                    val chevron2 = Path().apply {
                        moveTo(w * 0.32f, h * 0.66f)
                        lineTo(w * 0.50f, h * 0.52f)
                        lineTo(w * 0.68f, h * 0.66f)
                    }
                    drawPath(chevron1, AriseColors.AriseViolet, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(chevron2, Color.White, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "NEW RANK REACHED",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                color = AriseColors.AriseViolet
            )
            Text(
                text = rankTitle.uppercase(),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RankEmblemAnimationPreview() {
    AriseTheme(darkTheme = true) {
        RankEmblemAnimation(rankTitle = "Disciplined", visible = true, onFinished = {})
    }
}
