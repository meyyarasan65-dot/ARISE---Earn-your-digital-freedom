package com.arise.app.ui.animation.productivity

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay

/**
 * Priority 9a: Task Completion animation.
 * Animates checkbox fill & stroke checkmark in AriseBlue, dims completed title text smoothly,
 * and shows a brief reward pill before calling `onFinished()`.
 */
@Composable
fun TaskCompleteAnimation(
    taskTitle: String,
    rewardLabel: String = "+30 XP",
    completed: Boolean,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val checkProgress = remember { Animatable(if (completed) 1f else 0f) }
    var showReward by remember(visible) { mutableStateOf(false) }

    val boxColor by animateColorAsState(
        targetValue = if (completed) AriseColors.AriseBlue else AriseColors.AriseGrey,
        animationSpec = if (motion.allowMotion) AriseMotion.quickTween() else tween(0),
        label = "task_checkbox_color"
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (completed) 0.58f else 1f,
        animationSpec = if (motion.allowMotion) AriseMotion.quickTween() else tween(0),
        label = "task_title_alpha"
    )

    LaunchedEffect(visible, completed, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            checkProgress.snapTo(if (completed) 1f else 0f)
            showReward = completed
            delay(320L)
            onFinished()
            return@LaunchedEffect
        }

        if (completed) {
            checkProgress.snapTo(0f)
            checkProgress.animateTo(1f, tween(220, easing = AriseMotion.EaseOutExpo))
            showReward = true
            delay(560L)
            showReward = false
            onFinished()
        } else {
            checkProgress.animateTo(0f, tween(150))
            showReward = false
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(AriseMotion.quickTween()),
        exit = fadeOut(AriseMotion.quickTween())
    ) {
        Surface(
            color = AriseColors.AriseCardDark,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, boxColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Canvas(modifier = Modifier.size(22.dp)) {
                        drawRoundRect(
                            color = if (completed) boxColor else Color.Transparent,
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        drawRoundRect(
                            color = boxColor,
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        if (checkProgress.value > 0.01f) {
                            val path = Path().apply {
                                moveTo(size.width * 0.24f, size.height * 0.52f)
                                lineTo(size.width * 0.43f, size.height * 0.70f)
                                lineTo(size.width * 0.76f, size.height * 0.32f)
                            }
                            val seg = Path()
                            PathMeasure().apply { setPath(path, false) }
                                .getSegment(0f, PathMeasure().apply { setPath(path, false) }.length * checkProgress.value, seg, true)
                            drawPath(
                                path = seg,
                                color = AriseColors.AriseOnBlue,
                                style = Stroke(
                                    width = 2.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = taskTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        textDecoration = if (completed) TextDecoration.LineThrough else null,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { alpha = titleAlpha }
                    )
                }

                AnimatedVisibility(
                    visible = showReward,
                    enter = fadeIn(AriseMotion.quickTween()) + slideInVertically(AriseMotion.quickTween()) { it / 2 },
                    exit = fadeOut(AriseMotion.quickTween())
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Task completed",
                                style = MaterialTheme.typography.labelSmall,
                                color = AriseColors.AriseGrey
                            )
                            Text(
                                text = rewardLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = AriseColors.AriseBlue
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TaskCompleteAnimationPreview() {
    AriseTheme(darkTheme = true) {
        TaskCompleteAnimation(
            taskTitle = "Solve 3 graph problems",
            rewardLabel = "+30 XP",
            completed = true,
            visible = true,
            onFinished = {}
        )
    }
}
