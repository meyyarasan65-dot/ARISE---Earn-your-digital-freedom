package com.arise.app.ui.animation.gamification

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arise.app.ui.animation.common.ariseGlow
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme

/**
 * Priority 9f: Progress milestone ring completion drawn via Compose Canvas in AriseLime.
 */
@Composable
fun ProgressRing(
    progress: Float,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    ringColor: Color = AriseColors.AriseLime,
    onFinished: () -> Unit = {}
) {
    val motion = rememberMotionConfig()
    val clamped = progress.coerceIn(0f, 1f)
    val sweepAnim = remember { Animatable(0f) }

    LaunchedEffect(clamped, motion.reduceMotion, motion.isScreenVisible) {
        if (!motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            sweepAnim.snapTo(clamped)
            onFinished()
            return@LaunchedEffect
        }

        sweepAnim.animateTo(
            targetValue = clamped,
            animationSpec = tween(durationMillis = AriseMotion.DURATION_EMPHASIS_MS, easing = AriseMotion.EaseOutExpo)
        )
        onFinished()
    }

    val pct = (sweepAnim.value * 100f).toInt()
    val completed = clamped >= 1f

    Box(
        modifier = modifier
            .size(size)
            .ariseGlow(ringColor, alpha = if (completed) 0.28f else 0f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 8.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = AriseColors.AriseGrey.copy(alpha = 0.25f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * sweepAnim.value,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (completed) ringColor else Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AriseColors.AriseGrey
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProgressRingPreview() {
    AriseTheme(darkTheme = true) {
        ProgressRing(progress = 1f, label = "DAILY GOAL")
    }
}
