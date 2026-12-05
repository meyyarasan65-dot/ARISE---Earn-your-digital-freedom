package com.arise.app.domain.analytics

import com.arise.app.domain.model.AppUsageDaily
import com.arise.app.domain.model.CreditLedgerEntry
import com.arise.app.domain.model.DailyScoreBreakdown
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.RestDay
import com.arise.app.domain.model.SleepLogRecord
import com.arise.app.domain.model.WorkoutSession
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.progress.ProgressCalculators
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class WeeklyWorkoutBucket(
    val weekStartDate: LocalDate,
    val workoutCount: Int,
    val totalDurationSeconds: Int
)

data class SubjectFocusStat(
    val subject: String,
    val totalSeconds: Int,
    val sessionCount: Int
)

data class DailyCreditPoint(
    val localDate: String,
    val earnedSeconds: Int,
    val spentSeconds: Int
)

data class AnalyticsAppUsageItem(
    val packageName: String,
    val appLabel: String,
    val totalForegroundSeconds: Int,
    val totalLaunches: Int
)

data class AnalyticsSnapshot(
    val windowDays: Int,
    val totalWorkoutsInWindow: Int,
    val averageWorkoutsPerWeek: Float,
    val weeklyWorkouts: List<WeeklyWorkoutBucket>,
    val totalFocusSecondsInWindow: Int,
    val focusBySubject: List<SubjectFocusStat>,
    val totalCreditsEarnedSeconds: Int,
    val totalCreditsSpentSeconds: Int,
    val totalCreditsExpiredSeconds: Int,
    val dailyCredits: List<DailyCreditPoint>,
    val totalAppUsageSeconds: Int,
    val averageDailyAppUsageSeconds: Int,
    val topAppUsage: List<AnalyticsAppUsageItem>,
    val dailyScoreTrend: List<DailyScoreBreakdown>,
    val averageDailyScore: Int
)

object AnalyticsCalculator {

    fun calculate(
        today: LocalDate,
        windowDays: Int,
        workouts: List<WorkoutSession>,
        focusSessions: List<FocusSession>,
        ledgerEntries: List<CreditLedgerEntry>,
        appUsage: List<AppUsageDaily>,
        restDays: List<RestDay>,
        tasks: List<FocusTask>,
        sleepLogs: List<SleepLogRecord>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AnalyticsSnapshot {
        val safeWindow = windowDays.coerceAtLeast(1)
        val windowStart = today.minusDays((safeWindow - 1).toLong())
        val datesInWindow = (0 until safeWindow).map { offset ->
            windowStart.plusDays(offset.toLong())
        }
        val windowDateStrings = datesInWindow.map { it.toString() }.toSet()

        val completedWorkouts = workouts.filter { it.status == WorkoutSessionStatus.COMPLETED }
        val workoutDatesMap = completedWorkouts.groupBy { session ->
            Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zoneId).toLocalDate()
        }
        val workoutsInWindow = completedWorkouts.filter { session ->
            val d = Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zoneId).toLocalDate()
            !d.isBefore(windowStart) && !d.isAfter(today)
        }

        // Last 4 Monday-anchored weeks for workouts/week breakdown
        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weeklyBuckets = (3 downTo 0).map { weeksAgo ->
            val start = currentWeekStart.minusWeeks(weeksAgo.toLong())
            val end = start.plusDays(6)
            val weekSessions = completedWorkouts.filter { session ->
                val d = Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zoneId).toLocalDate()
                !d.isBefore(start) && !d.isAfter(end)
            }
            WeeklyWorkoutBucket(
                weekStartDate = start,
                workoutCount = weekSessions.size,
                totalDurationSeconds = weekSessions.sumOf { it.activeDurationSeconds }
            )
        }
        val avgWorkoutsPerWeek = (workoutsInWindow.size.toFloat() * 7f) / safeWindow.toFloat()

        // Focus hours in window
        val completedFocusInWindow = focusSessions.filter { session ->
            session.status == FocusSessionStatus.COMPLETED && session.localDate in windowDateStrings
        }
        val totalFocusSeconds = completedFocusInWindow.sumOf { it.targetDurationSeconds }
        val focusBySubject = completedFocusInWindow
            .groupBy { it.subjectTag.trim().ifBlank { "General" } }
            .map { (subject, sessions) ->
                SubjectFocusStat(
                    subject = subject,
                    totalSeconds = sessions.sumOf { it.targetDurationSeconds },
                    sessionCount = sessions.size
                )
            }
            .sortedByDescending { it.totalSeconds }

        // Credits earned vs spent in window
        val ledgerInWindow = ledgerEntries.filter { it.localDate in windowDateStrings }
        val totalEarned = ledgerInWindow
            .filter {
                it.type == LedgerTransactionType.EARN_WORKOUT ||
                    it.type == LedgerTransactionType.EARN_FOCUS
            }
            .sumOf { it.amountSeconds.coerceAtLeast(0) }
        val totalSpent = ledgerInWindow
            .filter {
                it.type == LedgerTransactionType.SPEND_APP ||
                    it.type == LedgerTransactionType.OVERRIDE_DEBT
            }
            .sumOf { (-it.amountSeconds).coerceAtLeast(0) }
        val totalExpired = ledgerInWindow
            .filter { it.type == LedgerTransactionType.EXPIRY }
            .sumOf { (-it.amountSeconds).coerceAtLeast(0) }

        val ledgerByDate = ledgerInWindow.groupBy { it.localDate }
        val dailyCredits = datesInWindow.map { date ->
            val key = date.toString()
            val entries = ledgerByDate[key].orEmpty()
            val earned = entries
                .filter {
                    it.type == LedgerTransactionType.EARN_WORKOUT ||
                        it.type == LedgerTransactionType.EARN_FOCUS
                }
                .sumOf { it.amountSeconds.coerceAtLeast(0) }
            val spent = entries
                .filter {
                    it.type == LedgerTransactionType.SPEND_APP ||
                        it.type == LedgerTransactionType.OVERRIDE_DEBT
                }
                .sumOf { (-it.amountSeconds).coerceAtLeast(0) }
            DailyCreditPoint(
                localDate = key,
                earnedSeconds = earned,
                spentSeconds = spent
            )
        }

        // App usage in window
        val usageInWindow = appUsage.filter { it.localDate in windowDateStrings }
        val totalAppUsageSeconds = usageInWindow.sumOf { it.foregroundSeconds.coerceAtLeast(0) }
        val avgDailyUsageSeconds = totalAppUsageSeconds / safeWindow
        val topAppUsage = usageInWindow
            .groupBy { it.packageName }
            .map { (pkg, rows) ->
                AnalyticsAppUsageItem(
                    packageName = pkg,
                    appLabel = rows.maxByOrNull { it.lastUsedEpochMs }?.appLabel ?: pkg,
                    totalForegroundSeconds = rows.sumOf { it.foregroundSeconds.coerceAtLeast(0) },
                    totalLaunches = rows.sumOf { it.launchCount.coerceAtLeast(0) }
                )
            }
            .sortedByDescending { it.totalForegroundSeconds }

        // Daily score trend (reuses ProgressCalculators.scoreForDate for consistency)
        val workoutDateSet = workoutDatesMap.keys
        val restDateSet = restDays.mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }.toSet()
        val focusDateSet = focusSessions
            .asSequence()
            .filter { it.status == FocusSessionStatus.COMPLETED }
            .mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }
            .toSet()
        val sleepDoneDateSet = sleepLogs
            .asSequence()
            .filter { it.completed }
            .mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }
            .toSet()

        val scoreTrend = datesInWindow.map { date ->
            ProgressCalculators.scoreForDate(
                date = date,
                workoutDates = workoutDateSet,
                restDates = restDateSet,
                focusDates = focusDateSet,
                tasks = tasks,
                sleepDoneDates = sleepDoneDateSet
            )
        }
        val avgScore = if (scoreTrend.isEmpty()) 0 else scoreTrend.sumOf { it.totalScore } / scoreTrend.size

        // Keep WorkoutSessionWithSets import unused avoidance: convert or remove unused import cleanly.
        return AnalyticsSnapshot(
            windowDays = safeWindow,
            totalWorkoutsInWindow = workoutsInWindow.size,
            averageWorkoutsPerWeek = avgWorkoutsPerWeek,
            weeklyWorkouts = weeklyBuckets,
            totalFocusSecondsInWindow = totalFocusSeconds,
            focusBySubject = focusBySubject,
            totalCreditsEarnedSeconds = totalEarned,
            totalCreditsSpentSeconds = totalSpent,
            totalCreditsExpiredSeconds = totalExpired,
            dailyCredits = dailyCredits,
            totalAppUsageSeconds = totalAppUsageSeconds,
            averageDailyAppUsageSeconds = avgDailyUsageSeconds,
            topAppUsage = topAppUsage,
            dailyScoreTrend = scoreTrend,
            averageDailyScore = avgScore
        )
    }
}
