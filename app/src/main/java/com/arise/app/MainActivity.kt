package com.arise.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.arise.app.core.permissions.PermissionHelper
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.data.productivity.ProductivityRepository
import com.arise.app.data.progress.ProgressRepository
import com.arise.app.data.wallet.WalletRepository
import com.arise.app.service.enforcement.BlockerServiceController
import com.arise.app.ui.animation.AnimationController
import com.arise.app.ui.animation.AriseAnimationEvent
import com.arise.app.ui.animation.freedom.AppUnlockedAnimation
import com.arise.app.ui.animation.freedom.CreditsEarnedAnimation
import com.arise.app.ui.animation.freedom.CreditsExhaustedAnimation
import com.arise.app.ui.animation.gamification.AchievementBadgeAnimation
import com.arise.app.ui.animation.gamification.DailyGoalCelebration
import com.arise.app.ui.animation.gamification.MissionCardFlip
import com.arise.app.ui.animation.gamification.RankEmblemAnimation
import com.arise.app.ui.animation.gamification.StreakFlameAnimation
import com.arise.app.ui.animation.launch.AwakeningAnimation
import com.arise.app.ui.animation.productivity.TaskCompleteAnimation
import com.arise.app.ui.animation.workout.LevelUpAnimation
import com.arise.app.ui.animation.workout.WorkoutCompleteAnimation
import com.arise.app.ui.animation.workout.XpEarnedAnimation
import com.arise.app.ui.theme.AriseColors
import com.arise.app.ui.navigation.AriseAppShell
import com.arise.app.ui.theme.AriseTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: BlockerPreferencesRepository
    @Inject lateinit var permissionHelper: PermissionHelper
    @Inject lateinit var serviceController: BlockerServiceController
    @Inject lateinit var walletRepository: WalletRepository
    @Inject lateinit var productivityRepository: ProductivityRepository
    @Inject lateinit var progressRepository: ProgressRepository
    @Inject lateinit var animationController: AnimationController

    private var pendingTabRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingTabRoute = intent?.getStringExtra(EXTRA_NAVIGATE_TAB)

        // Keep XP/level progression observer active across all tabs while app is visible
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                progressRepository.observeDashboardProgress().collect { }
            }
        }

        val startOnOnboarding = !permissionHelper.snapshot().coreBlockingReady

        setContent {
            val config by preferencesRepository.config.collectAsStateWithLifecycle()
            val currentAnim by animationController.currentEvent.collectAsStateWithLifecycle()
            var showAwakening by remember { mutableStateOf(savedInstanceState == null) }

            AriseTheme(darkTheme = config.isDarkTheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AriseAppShell(
                        startOnOnboarding = startOnOnboarding,
                        pendingTabRoute = pendingTabRoute,
                        onPendingTabConsumed = { pendingTabRoute = null }
                    )
                    AwakeningAnimation(
                        visible = showAwakening,
                        onFinished = { showAwakening = false }
                    )
                    when (val evt = currentAnim) {
                        is AriseAnimationEvent.WorkoutComplete -> WorkoutCompleteAnimation(
                            workoutTitle = evt.workoutTitle,
                            xpGained = evt.xpGained,
                            progressAfter = evt.progressAfter,
                            visible = true,
                            onFinished = animationController::consumeCurrent
                        )
                        is AriseAnimationEvent.XpEarned -> XpEarnedAnimation(
                            amount = evt.amount,
                            progressBefore = evt.progressBefore,
                            progressAfter = evt.progressAfter,
                            visible = true,
                            onFinished = animationController::consumeCurrent
                        )
                        is AriseAnimationEvent.LevelUp -> LevelUpAnimation(
                            newLevel = evt.newLevel,
                            rankTitle = evt.rankTitle,
                            visible = true,
                            onFinished = animationController::consumeCurrent
                        )
                        is AriseAnimationEvent.CreditsEarned -> CreditsEarnedAnimation(
                            minutesEarned = evt.minutesEarned,
                            previousBalanceMinutes = evt.previousBalanceMinutes,
                            newBalanceMinutes = evt.newBalanceMinutes,
                            visible = true,
                            onFinished = animationController::consumeCurrent
                        )
                        is AriseAnimationEvent.AppUnlocked -> AppUnlockedAnimation(
                            appName = evt.appName,
                            visible = true,
                            onFinished = animationController::consumeCurrent
                        )
                        is AriseAnimationEvent.CreditsExhausted -> CreditsExhaustedAnimation(
                            startMinutes = evt.startMinutes,
                            appName = evt.appName,
                            visible = true,
                            onFinished = animationController::consumeCurrent
                        )
                        is AriseAnimationEvent.DailyGoal -> DailyGoalCelebration(
                            goalTitle = evt.goalTitle,
                            visible = true,
                            onFinished = animationController::consumeCurrent
                        )
                        is AriseAnimationEvent.TaskComplete -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.72f))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TaskCompleteAnimation(
                                taskTitle = evt.taskTitle,
                                rewardLabel = evt.rewardLabel,
                                completed = true,
                                visible = true,
                                onFinished = animationController::consumeCurrent
                            )
                        }
                        is AriseAnimationEvent.AchievementBadge -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center
                        ) {
                            AchievementBadgeAnimation(
                                badgeTitle = evt.badgeTitle,
                                subtitle = evt.subtitle,
                                visible = true,
                                onFinished = animationController::consumeCurrent
                            )
                        }
                        is AriseAnimationEvent.StreakFlame -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center
                        ) {
                            StreakFlameAnimation(
                                streakDays = evt.streakDays,
                                visible = true,
                                onFinished = animationController::consumeCurrent
                            )
                        }
                        is AriseAnimationEvent.MissionFlip -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.72f))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            MissionCardFlip(
                                missionTitle = evt.missionTitle,
                                visible = true,
                                onFinished = animationController::consumeCurrent
                            )
                        }
                        is AriseAnimationEvent.RankEmblem -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AriseColors.AriseVoidBlack.copy(alpha = 0.88f)),
                            contentAlignment = Alignment.Center
                        ) {
                            RankEmblemAnimation(
                                rankTitle = evt.rankTitle,
                                visible = true,
                                onFinished = animationController::consumeCurrent
                            )
                        }
                        null -> Unit
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_NAVIGATE_TAB)?.let {
            pendingTabRoute = it
        }
    }

    override fun onResume() {
        super.onResume()
        serviceController.ensureStartedIfNeeded()
        lifecycleScope.launch {
            walletRepository.reconcileExpiryIfNeeded()
            productivityRepository.reconcileActiveFocusIfExpired()
        }
    }

    companion object {
        const val EXTRA_NAVIGATE_TAB = "extra_navigate_tab"
        const val TAB_HOME = "home"
        const val TAB_TRAIN = "train"
        const val TAB_FOCUS = "focus"
        const val TAB_WALLET = "wallet"
    }
}
