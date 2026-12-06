package com.arise.app.ui.animation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arise.app.ui.animation.freedom.AppUnlockedAnimation
import com.arise.app.ui.animation.freedom.CreditsEarnedAnimation
import com.arise.app.ui.animation.freedom.CreditsExhaustedAnimation
import com.arise.app.ui.animation.gamification.AchievementBadgeAnimation
import com.arise.app.ui.animation.gamification.DailyGoalCelebration
import com.arise.app.ui.animation.gamification.MissionCardFlip
import com.arise.app.ui.animation.gamification.ProgressRing
import com.arise.app.ui.animation.gamification.RankEmblemAnimation
import com.arise.app.ui.animation.gamification.StreakFlameAnimation
import com.arise.app.ui.animation.launch.AwakeningAnimation
import com.arise.app.ui.animation.launch.SystemInitAnimation
import com.arise.app.ui.animation.productivity.FocusModeAnimation
import com.arise.app.ui.animation.productivity.TaskCompleteAnimation
import com.arise.app.ui.animation.workout.LevelUpAnimation
import com.arise.app.ui.animation.workout.WorkoutCompleteAnimation
import com.arise.app.ui.animation.workout.XpEarnedAnimation
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.theme.AriseTheme

private enum class GalleryDemo(
    val title: String,
    val description: String,
    val accent: Color
) {
    AWAKENING("1a. ARISE Awakening", "Dark screen -> emblem violet glow -> lime & blue arcs -> tagline", AriseColors.AriseViolet),
    SYSTEM_INIT("1b. System Initialization", "INITIALIZING ARISE SYSTEM -> Canvas progress -> SYSTEM READY.", AriseColors.AriseBlue),
    WORKOUT_COMPLETE("2. Workout Completed", "Lime circle -> self-drawing checkmark -> XP counter -> bar fill", AriseColors.AriseLime),
    XP_EARNED("3. XP Earned (Signature)", "Floating +50 XP upward fade + Violet particle burst + XP bar", AriseColors.AriseViolet),
    LEVEL_UP("4. Level Up (Signature)", "Dark backdrop -> expanding Violet ring -> new level + glow", AriseColors.AriseViolet),
    FOCUS_MODE("5. Focus Mode Activated", "Blue circular timer ring + FOCUS MODE ACTIVATED.", AriseColors.AriseBlue),
    CREDITS_EARNED("6. Credits Earned", "Lime particles to wallet -> animated counter -> +15 MINUTES EARNED.", AriseColors.AriseLime),
    APP_UNLOCKED("7. App Unlocked (Signature)", "Canvas padlock opening -> Lime flare -> DIGITAL FREEDOM UNLOCKED.", AriseColors.AriseLime),
    CREDITS_EXHAUSTED("8. Credits Exhausted", "Counter to zero -> AriseRed warning pulse -> TIME'S UP.", AriseColors.AriseRed),
    TASK_COMPLETE("9a. Task Completion", "Animated Blue checkbox -> dimmed title -> +30 XP reward", AriseColors.AriseBlue),
    ACHIEVEMENT("9b. Achievement Badge", "Violet badge spring reveal with subtle ambient glow", AriseColors.AriseViolet),
    STREAK_FLAME("9c. Daily Streak Flame", "Lime flame ignition + animated streak day counter", AriseColors.AriseLime),
    MISSION_FLIP("9d. Mission Card Flip", "Blue 3D Y-axis card flip to completed badge", AriseColors.AriseBlue),
    RANK_EMBLEM("9e. Rank Emblem", "Violet hexagonal crest reveal with chevrons", AriseColors.AriseViolet),
    PROGRESS_RING("9f. Progress Milestone Ring", "Lime Canvas progress ring completion", AriseColors.AriseLime),
    DAILY_GOAL("9g. Daily Goal Celebration", "Dual Lime + Violet celebration particle burst", AriseColors.AriseLime)
}

/**
 * Debug Animation Gallery screen listing every animation in the ARISE motion system
 * with an event-triggered Play button.
 */
@Composable
fun AnimationGalleryScreen(
    onBack: () -> Unit
) {
    var activeDemo by remember { mutableStateOf<GalleryDemo?>(null) }
    var ringProgress by remember { mutableFloatStateOf(0.45f) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DEBUG MOTION SYSTEM",
                            style = MaterialTheme.typography.labelSmall,
                            color = AriseColors.AriseViolet
                        )
                        Text(
                            text = "Animation Gallery",
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                    OutlinedButton(onClick = onBack, shape = RoundedCornerShape(10.dp)) {
                        Text("Back", maxLines = 1, softWrap = false)
                    }
                }
            }

            items(GalleryDemo.entries, key = { it.name }) { demo ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = demo.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = demo.accent
                            )
                            Text(
                                text = demo.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                if (demo == GalleryDemo.PROGRESS_RING) {
                                    ringProgress = if (ringProgress >= 1f) 0.4f else 1f
                                }
                                activeDemo = demo
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = demo.accent),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Play",
                                color = AriseColors.AriseVoidBlack,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }

        // Overlay / Inline playback hosts
        AwakeningAnimation(
            visible = activeDemo == GalleryDemo.AWAKENING,
            onFinished = { activeDemo = null }
        )
        SystemInitAnimation(
            visible = activeDemo == GalleryDemo.SYSTEM_INIT,
            onFinished = { activeDemo = null }
        )
        WorkoutCompleteAnimation(
            workoutTitle = "Push & Core Session",
            xpGained = 140,
            progressAfter = 0.78f,
            visible = activeDemo == GalleryDemo.WORKOUT_COMPLETE,
            onFinished = { activeDemo = null }
        )
        XpEarnedAnimation(
            amount = 50,
            progressBefore = 0.35f,
            progressAfter = 0.68f,
            visible = activeDemo == GalleryDemo.XP_EARNED,
            onFinished = { activeDemo = null }
        )
        LevelUpAnimation(
            newLevel = 3,
            rankTitle = "Disciplined",
            visible = activeDemo == GalleryDemo.LEVEL_UP,
            onFinished = { activeDemo = null }
        )
        FocusModeAnimation(
            durationMinutes = 25,
            isStudyMode = true,
            visible = activeDemo == GalleryDemo.FOCUS_MODE,
            onFinished = { activeDemo = null }
        )
        CreditsEarnedAnimation(
            minutesEarned = 15,
            previousBalanceMinutes = 10,
            newBalanceMinutes = 25,
            visible = activeDemo == GalleryDemo.CREDITS_EARNED,
            onFinished = { activeDemo = null }
        )
        AppUnlockedAnimation(
            appName = "YouTube",
            visible = activeDemo == GalleryDemo.APP_UNLOCKED,
            onFinished = { activeDemo = null }
        )
        CreditsExhaustedAnimation(
            startMinutes = 5,
            appName = "Instagram",
            visible = activeDemo == GalleryDemo.CREDITS_EXHAUSTED,
            onFinished = { activeDemo = null }
        )
        AchievementBadgeAnimation(
            badgeTitle = "PR: 25 Push-ups",
            visible = activeDemo == GalleryDemo.ACHIEVEMENT,
            onFinished = { activeDemo = null }
        )
        DailyGoalCelebration(
            goalTitle = "Daily Score 100 / 100",
            visible = activeDemo == GalleryDemo.DAILY_GOAL,
            onFinished = { activeDemo = null }
        )

        if (activeDemo in setOf(
                GalleryDemo.TASK_COMPLETE,
                GalleryDemo.STREAK_FLAME,
                GalleryDemo.MISSION_FLIP,
                GalleryDemo.RANK_EMBLEM,
                GalleryDemo.PROGRESS_RING
            )
        ) {
            Surface(
                color = AriseColors.AriseVoidBlack.copy(alpha = 0.85f),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TaskCompleteAnimation(
                        taskTitle = "Finish DBMS Assignment",
                        rewardLabel = "+30 XP",
                        completed = true,
                        visible = activeDemo == GalleryDemo.TASK_COMPLETE,
                        onFinished = { activeDemo = null }
                    )
                    StreakFlameAnimation(
                        streakDays = 7,
                        visible = activeDemo == GalleryDemo.STREAK_FLAME,
                        onFinished = { activeDemo = null }
                    )
                    MissionCardFlip(
                        missionTitle = "Complete 1 Focus Session",
                        visible = activeDemo == GalleryDemo.MISSION_FLIP,
                        onFinished = { activeDemo = null }
                    )
                    RankEmblemAnimation(
                        rankTitle = "Disciplined",
                        visible = activeDemo == GalleryDemo.RANK_EMBLEM,
                        onFinished = { activeDemo = null }
                    )
                    if (activeDemo == GalleryDemo.PROGRESS_RING) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ProgressRing(
                                progress = ringProgress,
                                label = "MILESTONE"
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedButton(onClick = { activeDemo = null }) {
                                Text("Close")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AnimationGalleryScreenPreview() {
    AriseTheme(darkTheme = true) {
        AnimationGalleryScreen(onBack = {})
    }
}
