package com.arise.app.domain.productivity

import com.arise.app.domain.model.DailyMissionsStatus
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.wallet.CreditFormatters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class FocusRewardResult(
    val sessionId: Long,
    val subjectLabel: String,
    val durationMinutes: Int,
    val rawRewardSeconds: Int,
    val creditedSeconds: Int,
    val capHit: Boolean,
    val capNotice: String?,
    val newBalanceSeconds: Int,
    val alreadyCredited: Boolean = false
)

data class SubjectFocusStat(
    val subject: String,
    val totalSeconds: Int,
    val sessionCount: Int
)

data class FocusStatsSummary(
    val totalFocusSeconds: Int = 0,
    val todayFocusSeconds: Int = 0,
    val weeklyFocusSeconds: Int = 0,
    val bestDayDate: String? = null,
    val bestDaySeconds: Int = 0,
    val subjectStats: List<SubjectFocusStat> = emptyList()
)

object FocusRewardCalculator {

    fun rawRewardForDurationSeconds(
        targetDurationSeconds: Int,
        settings: WalletSettings
    ): Int {
        val minutes = (targetDurationSeconds / 60).coerceAtLeast(0)
        return when (minutes) {
            25 -> settings.focusReward25MinSeconds
            45 -> settings.focusReward45MinSeconds
            50 -> settings.focusReward50MinSeconds
            90 -> settings.focusReward90MinSeconds
            else -> minutes * settings.focusCustomRewardPerMinuteSeconds.coerceAtLeast(0)
        }.coerceAtLeast(0)
    }

    fun calculate(
        session: FocusSession,
        alreadyEarnedFocusTodaySeconds: Int,
        settings: WalletSettings
    ): FocusRewardResult? {
        if (session.status != FocusSessionStatus.COMPLETED) return null

        val raw = rawRewardForDurationSeconds(session.targetDurationSeconds, settings)
        val remainingCap = (settings.dailyFocusCapSeconds - alreadyEarnedFocusTodaySeconds)
            .coerceAtLeast(0)
        val credited = minOf(raw, remainingCap)
        val capHit = raw > remainingCap

        val capNotice = if (capHit) {
            val capMin = settings.dailyFocusCapSeconds / 60
            if (credited == 0) {
                "Daily focus cap (${capMin}m) already reached today."
            } else {
                "Daily focus cap (${capMin}m) reached — credited ${CreditFormatters.formatSeconds(credited)} of ${CreditFormatters.formatSeconds(raw)}."
            }
        } else {
            null
        }

        val label = session.subjectTag.ifBlank { session.linkedTaskTitle ?: "Focus session" }
        return FocusRewardResult(
            sessionId = session.id,
            subjectLabel = label,
            durationMinutes = (session.targetDurationSeconds / 60).coerceAtLeast(1),
            rawRewardSeconds = raw,
            creditedSeconds = credited,
            capHit = capHit,
            capNotice = capNotice,
            newBalanceSeconds = 0
        )
    }
}

object FocusStatsCalculator {

    fun summarize(
        sessions: List<FocusSession>,
        today: LocalDate
    ): FocusStatsSummary {
        val completed = sessions.filter { it.status == FocusSessionStatus.COMPLETED }
        if (completed.isEmpty()) return FocusStatsSummary()

        val todayStr = today.toString()
        val weekStartStr = today.minusDays(6).toString()

        var totalSeconds = 0
        var todaySeconds = 0
        var weeklySeconds = 0
        val byDay = mutableMapOf<String, Int>()
        val bySubject = mutableMapOf<String, Pair<Int, Int>>()

        for (session in completed) {
            val dur = session.actualDurationSeconds.coerceAtLeast(0)
            totalSeconds += dur
            if (session.localDate == todayStr) {
                todaySeconds += dur
            }
            if (session.localDate >= weekStartStr && session.localDate <= todayStr) {
                weeklySeconds += dur
            }
            byDay[session.localDate] = (byDay[session.localDate] ?: 0) + dur

            val subjectKey = session.subjectTag.trim().ifBlank { "General" }
            val prev = bySubject[subjectKey]
            bySubject[subjectKey] = if (prev == null) {
                dur to 1
            } else {
                (prev.first + dur) to (prev.second + 1)
            }
        }

        val bestDay = byDay.maxByOrNull { it.value }
        val subjectStats = bySubject.entries
            .map { (subject, pair) ->
                SubjectFocusStat(
                    subject = subject,
                    totalSeconds = pair.first,
                    sessionCount = pair.second
                )
            }
            .sortedByDescending { it.totalSeconds }

        return FocusStatsSummary(
            totalFocusSeconds = totalSeconds,
            todayFocusSeconds = todaySeconds,
            weeklyFocusSeconds = weeklySeconds,
            bestDayDate = bestDay?.key,
            bestDaySeconds = bestDay?.value ?: 0,
            subjectStats = subjectStats
        )
    }
}

object DailyMissionsCalculator {

    fun calculate(
        today: LocalDate,
        completedWorkouts: List<WorkoutSessionWithSets>,
        isRestDayToday: Boolean,
        focusSessions: List<FocusSession>,
        tasks: List<FocusTask>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DailyMissionsStatus {
        val todayStr = today.toString()

        val hasWorkoutToday = completedWorkouts.any { item ->
            item.session.status == WorkoutSessionStatus.COMPLETED &&
                Instant.ofEpochMilli(item.session.startedAtEpochMs)
                    .atZone(zoneId)
                    .toLocalDate() == today
        }

        val hasFocusToday = focusSessions.any {
            it.status == FocusSessionStatus.COMPLETED && it.localDate == todayStr
        }

        val todayPriorities = tasks.filter { it.priorityForDate == todayStr }
        val selectedCount = todayPriorities.size
        val completedCount = todayPriorities.count { it.isCompleted }

        return DailyMissionsStatus(
            workoutOrRestDone = hasWorkoutToday || isRestDayToday,
            isRestDayToday = isRestDayToday,
            focusSessionDone = hasFocusToday,
            prioritiesSelectedCount = selectedCount,
            prioritiesCompletedCount = completedCount,
            threePrioritiesDone = selectedCount >= 3 && completedCount >= 3
        )
    }
}
