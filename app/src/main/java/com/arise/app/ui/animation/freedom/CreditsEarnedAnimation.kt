package com.arise.app.ui.animation.freedom

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.R
import com.arise.app.ui.animation.common.AnimatedCounter
import com.arise.app.ui.animation.common.ParticleStreamCanvas
import com.arise.app.ui.animation.common.ariseGlow
import com.arise.app.ui.animation.common.rememberMotionConfig
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseMotion
import com.arise.app.ui.theme.AriseTheme
import kotlinx.coroutines.delay

/**
 * Priority 6: Credits Earned animation.
 * Streams Lime energy particles into the wallet, increments the credit counter upward, and displays
 * "+N MINUTES EARNED." before calling `onFinished()`.
 */
@Composable
fun CreditsEarnedAnimation(
    minutesEarned: Int,
    previousBalanceMinutes: Int,
    newBalanceMinutes: Int,
    visible: Boolean,
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    var displayedBalance by remember(visible, previousBalanceMinutes) {
        mutableIntStateOf(previousBalanceMinutes)
    }
    val bannerAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible, minutesEarned, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            displayedBalance = newBalanceMinutes
            bannerAlpha.snapTo(1f)
            delay(360L)
            onFinished()
            return@LaunchedEffect
        }

        displayedBalance = previousBalanceMinutes
        bannerAlpha.snapTo(0f)
        bannerAlpha.animateTo(1f, tween(180))
        delay(220L)
        displayedBalance = newBalanceMinutes
        delay(560L)
        onFinished()
    }

    val unitWord = if (minutesEarned == 1) "MINUTE" else "MINUTES"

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
            Surface(
                color = AriseColors.AriseCardDark,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .widthIn(min = 260.dp, max = 330.dp)
                    .ariseGlow(AriseColors.AriseLime, alpha = 0.28f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .padding(20.dp)
                ) {
                    ParticleStreamCanvas(
                        active = visible,
                        color = AriseColors.AriseLime,
                        particleCount = 16,
                        durationMs = 580,
                        modifier = Modifier.fillMaxSize()
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = bannerAlpha.value },
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "WALLET CREDIT",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                                color = AriseColors.AriseGrey
                            )
                            Icon(
                                painter = painterResource(id = R.drawable.ic_nav_wallet),
                                contentDescription = "Wallet",
                                tint = AriseColors.AriseLime,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        AnimatedCounter(
                            targetValue = displayedBalance,
                            style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            formatter = { "${it}m" }
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "+$minutesEarned $unitWord EARNED.",
                            style = MaterialTheme.typography.titleMedium.copy(
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AriseColors.AriseLime
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CreditsEarnedAnimationPreview() {
    AriseTheme(darkTheme = true) {
        CreditsEarnedAnimation(
            minutesEarned = 15,
            previousBalanceMinutes = 10,
            newBalanceMinutes = 25,
            visible = true,
            onFinished = {}
        )
    }
}
