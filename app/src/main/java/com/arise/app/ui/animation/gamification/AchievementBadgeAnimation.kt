package com.arise.app.ui.animation.gamification

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.R
import com.arise.app.ui.animation.common.ariseGlow
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay

/**
 * Priority 9b: Achievement Unlocked badge reveal in AriseViolet with subtle ambient glow.
 */
@Composable
fun AchievementBadgeAnimation(
    badgeTitle: String,
    subtitle: String = "Personal Best Unlocked",
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val reveal = remember { Animatable(0f) }

    LaunchedEffect(visible, badgeTitle, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            reveal.snapTo(1f)
            delay(380L)
            onFinished()
            return@LaunchedEffect
        }

        reveal.snapTo(0.55f)
        reveal.animateTo(1f, AriseMotion.crispSpring())
        delay(560L)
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
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = AriseColors.AriseCardDark,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, AriseColors.AriseViolet),
                modifier = Modifier
                    .widthIn(min = 240.dp, max = 320.dp)
                    .ariseGlow(AriseColors.AriseViolet, alpha = 0.34f * reveal.value)
                    .graphicsLayer {
                        val s = reveal.value
                        scaleX = s
                        scaleY = s
                    }
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_trophy),
                        contentDescription = badgeTitle,
                        tint = AriseColors.AriseViolet,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "ACHIEVEMENT UNLOCKED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.8.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = AriseColors.AriseViolet
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = badgeTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AriseColors.AriseGrey,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AchievementBadgeAnimationPreview() {
    AriseTheme(darkTheme = true) {
        AchievementBadgeAnimation(
            badgeTitle = "New Pull-ups PR: 15 Reps",
            visible = true,
            onFinished = {}
        )
    }
}
