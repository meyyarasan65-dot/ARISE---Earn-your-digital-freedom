package com.arise.app.ui.animation.launch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
 * Priority 1b: System Initialization overlay.
 * Displays "INITIALIZING ARISE SYSTEM..." with an animated Canvas progress track, transitions
 * cleanly to "SYSTEM READY.", and invokes `onFinished`.
 */
@Composable
fun SystemInitAnimation(
    visible: Boolean,
    initializingLabel: String = "INITIALIZING ARISE SYSTEM...",
    readyLabel: String = "SYSTEM READY.",
    onFinished: () -> Unit
) {
    val motion = rememberMotionConfig()
    val progress = remember { Animatable(0f) }
    var isReady by remember(visible) { mutableStateOf(false) }

    LaunchedEffect(visible, motion.reduceMotion, motion.isScreenVisible) {
        if (!visible || !motion.isScreenVisible) return@LaunchedEffect

        if (motion.reduceMotion) {
            progress.snapTo(1f)
            isReady = true
            delay(250L)
            onFinished()
            return@LaunchedEffect
        }

        isReady = false
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = AriseMotion.DURATION_SYSTEM_INIT_MS - 300,
                easing = AriseMotion.EaseOutExpo
            )
        )
        isReady = true
        delay(320L)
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
                .background(AriseColors.AriseVoidBlack)
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 320.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedContent(
                    targetState = isReady,
                    transitionSpec = {
                        fadeIn(AriseMotion.quickTween()) togetherWith fadeOut(AriseMotion.quickTween())
                    },
                    label = "system_init_label"
                ) { ready ->
                    Text(
                        text = if (ready) readyLabel else initializingLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (ready) AriseColors.AriseLime else AriseColors.AriseBlue
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                ) {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = AriseColors.AriseCardElevatedDark,
                        cornerRadius = corner
                    )
                    val fillWidth = (size.width * progress.value.coerceIn(0f, 1f))
                    if (fillWidth > 0f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    AriseColors.AriseBlue,
                                    AriseColors.AriseViolet,
                                    AriseColors.AriseLime
                                )
                            ),
                            topLeft = Offset.Zero,
                            size = Size(fillWidth, size.height),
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
private fun SystemInitAnimationPreview() {
    AriseTheme(darkTheme = true) {
        SystemInitAnimation(visible = true, onFinished = {})
    }
}
