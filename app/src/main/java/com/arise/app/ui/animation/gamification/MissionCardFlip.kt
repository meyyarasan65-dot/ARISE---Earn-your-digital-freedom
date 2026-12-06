package com.arise.app.ui.animation.gamification

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay

/**
 * Priority 9d: Mission Completed card flip in AriseBlue.
 * Flips around the Y-axis smoothly from front state to completed badge, then notifies `onFinished()`.
 */
@Composable
fun MissionCardFlip(
    missionTitle: String,
    rewardText: String = "MISSION COMPLETED",
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val rotation = remember { Animatable(0f) }

    LaunchedEffect(visible, missionTitle, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            rotation.snapTo(180f)
            delay(360L)
            onFinished()
            return@LaunchedEffect
        }

        rotation.snapTo(0f)
        rotation.animateTo(180f, tween(460, easing = AriseMotion.EaseOutExpo))
        delay(540L)
        onFinished()
    }

    val showingBack = rotation.value >= 90f

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(AriseMotion.quickTween()),
        exit = fadeOut(AriseMotion.quickTween())
    ) {
        Surface(
            color = AriseColors.AriseCardDark,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (showingBack) AriseColors.AriseBlue else AriseColors.AriseOutlineDark
            ),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    rotationY = rotation.value
                    cameraDistance = 12f * density
                }
        ) {
            if (!showingBack) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = missionTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "OPEN",
                        style = MaterialTheme.typography.labelSmall,
                        color = AriseColors.AriseGrey
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .graphicsLayer { rotationY = 180f },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = rewardText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = AriseColors.AriseBlue
                    )
                    Text(
                        text = missionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MissionCardFlipPreview() {
    AriseTheme(darkTheme = true) {
        MissionCardFlip(
            missionTitle = "Complete 1 Focus Session",
            visible = true,
            onFinished = {}
        )
    }
}
