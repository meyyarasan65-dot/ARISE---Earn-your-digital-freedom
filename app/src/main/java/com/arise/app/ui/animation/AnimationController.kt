package com.arise.app.ui.animation

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AriseAnimationEvent {
    @Immutable
    data class WorkoutComplete(
        val workoutTitle: String,
        val xpGained: Int,
        val progressAfter: Float
    ) : AriseAnimationEvent

    @Immutable
    data class XpEarned(
        val amount: Int,
        val progressBefore: Float,
        val progressAfter: Float
    ) : AriseAnimationEvent

    @Immutable
    data class LevelUp(
        val newLevel: Int,
        val rankTitle: String
    ) : AriseAnimationEvent

    @Immutable
    data class CreditsEarned(
        val minutesEarned: Int,
        val previousBalanceMinutes: Int,
        val newBalanceMinutes: Int
    ) : AriseAnimationEvent

    @Immutable
    data class AppUnlocked(
        val appName: String
    ) : AriseAnimationEvent

    @Immutable
    data class CreditsExhausted(
        val startMinutes: Int,
        val appName: String
    ) : AriseAnimationEvent

    @Immutable
    data class DailyGoal(
        val goalTitle: String
    ) : AriseAnimationEvent

    @Immutable
    data class TaskComplete(
        val taskTitle: String,
        val rewardLabel: String
    ) : AriseAnimationEvent

    @Immutable
    data class AchievementBadge(
        val badgeTitle: String,
        val subtitle: String
    ) : AriseAnimationEvent

    @Immutable
    data class StreakFlame(
        val streakDays: Int
    ) : AriseAnimationEvent

    @Immutable
    data class MissionFlip(
        val missionTitle: String
    ) : AriseAnimationEvent

    @Immutable
    data class RankEmblem(
        val rankTitle: String
    ) : AriseAnimationEvent
}

/**
 * Event-driven FIFO queue coordinator for full-screen and modal animations.
 * Plays one animation at a time so chained rewards (e.g., Workout -> Level Up -> Credits Earned)
 * never collide or overlap.
 */
@Singleton
class AnimationController @Inject constructor() {

    private val lock = Any()
    private val queue = ArrayDeque<AriseAnimationEvent>()

    private val _currentEvent = MutableStateFlow<AriseAnimationEvent?>(null)
    val currentEvent: StateFlow<AriseAnimationEvent?> = _currentEvent.asStateFlow()

    fun enqueue(event: AriseAnimationEvent) {
        synchronized(lock) {
            if (_currentEvent.value == null) {
                _currentEvent.value = event
            } else {
                // Avoid queuing exact duplicate back-to-back events
                if (queue.lastOrNull() != event && _currentEvent.value != event) {
                    queue.addLast(event)
                }
            }
        }
    }

    fun consumeCurrent() {
        synchronized(lock) {
            _currentEvent.value = if (queue.isNotEmpty()) queue.removeFirst() else null
        }
    }

    fun triggerWorkoutComplete(title: String, xpGained: Int, progressAfter: Float) {
        enqueue(AriseAnimationEvent.WorkoutComplete(title, xpGained, progressAfter.coerceIn(0f, 1f)))
    }

    fun triggerXpEarned(amount: Int, progressBefore: Float, progressAfter: Float) {
        if (amount <= 0) return
        enqueue(
            AriseAnimationEvent.XpEarned(
                amount = amount,
                progressBefore = progressBefore.coerceIn(0f, 1f),
                progressAfter = progressAfter.coerceIn(0f, 1f)
            )
        )
    }

    fun triggerLevelUp(newLevel: Int, rankTitle: String) {
        enqueue(AriseAnimationEvent.LevelUp(newLevel, rankTitle))
    }

    fun triggerCreditsEarned(minutesEarned: Int, previousBalanceMinutes: Int, newBalanceMinutes: Int) {
        if (minutesEarned <= 0) return
        enqueue(
            AriseAnimationEvent.CreditsEarned(
                minutesEarned = minutesEarned,
                previousBalanceMinutes = previousBalanceMinutes,
                newBalanceMinutes = newBalanceMinutes
            )
        )
    }

    fun triggerAppUnlocked(appName: String) {
        enqueue(AriseAnimationEvent.AppUnlocked(appName))
    }

    fun triggerCreditsExhausted(startMinutes: Int, appName: String) {
        enqueue(AriseAnimationEvent.CreditsExhausted(startMinutes, appName))
    }

    fun triggerDailyGoal(goalTitle: String) {
        enqueue(AriseAnimationEvent.DailyGoal(goalTitle))
    }

    fun triggerTaskComplete(taskTitle: String, rewardLabel: String = "+30 XP") {
        enqueue(AriseAnimationEvent.TaskComplete(taskTitle, rewardLabel))
    }

    fun triggerAchievementBadge(badgeTitle: String, subtitle: String = "Personal Best Unlocked") {
        enqueue(AriseAnimationEvent.AchievementBadge(badgeTitle, subtitle))
    }

    fun triggerStreakFlame(streakDays: Int) {
        if (streakDays <= 0) return
        enqueue(AriseAnimationEvent.StreakFlame(streakDays))
    }

    fun triggerMissionFlip(missionTitle: String) {
        enqueue(AriseAnimationEvent.MissionFlip(missionTitle))
    }

    fun triggerRankEmblem(rankTitle: String) {
        enqueue(AriseAnimationEvent.RankEmblem(rankTitle))
    }
}
