package com.arise.app.ui.animation.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.arise.app.ui.theme.AriseMotion

/**
 * Animated integer readout backed by Compose AnimatedContent.
 * Slides upward when increasing, downward when decreasing, and degrades to a plain crossfade
 * (or instant switch) when reduced-motion is active.
 */
@Composable
fun AnimatedCounter(
    targetValue: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    formatter: (Int) -> String = { it.toString() }
) {
    val motion = rememberMotionConfig()

    if (!motion.allowMotion) {
        Text(
            text = formatter(targetValue),
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = modifier
        )
        return
    }

    AnimatedContent(
        targetState = targetValue,
        transitionSpec = {
            if (targetState >= initialState) {
                (slideInVertically(AriseMotion.quickTween()) { h -> h / 2 } + fadeIn(AriseMotion.quickTween()))
                    .togetherWith(slideOutVertically(AriseMotion.quickTween()) { h -> -h / 2 } + fadeOut(AriseMotion.quickTween()))
            } else {
                (slideInVertically(AriseMotion.quickTween()) { h -> -h / 2 } + fadeIn(AriseMotion.quickTween()))
                    .togetherWith(slideOutVertically(AriseMotion.quickTween()) { h -> h / 2 } + fadeOut(AriseMotion.quickTween()))
            }
        },
        modifier = modifier,
        label = "arise_animated_counter"
    ) { value ->
        Text(
            text = formatter(value),
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false
        )
    }
}
