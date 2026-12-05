package com.arise.app.domain.analytics

import com.arise.app.domain.model.AppUsageDaily
import com.arise.app.domain.model.CreditLedgerEntry
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.RestDay
import com.arise.app.domain.model.SleepLogRecord
import com.arise.app.domain.model.TaskPriority
import com.arise.app.domain.model.WorkoutSession
import com.arise.app.domain.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class AnalyticsCalculatorTest {

    @Test
    fun calculatesWorkoutsFocusCreditsUsageAndScoreTrendAcrossWindow() {
        val zone = ZoneOffset.UTC
        val today = LocalDate.of(2026, 4, 7)
        val todayMs = today.atStartOfDay(zone).plusHours(9).toInstant().toEpochMilli()
        val twoDaysAgo = today.minusDays(2)
        val twoDaysAgoMs = twoDaysAgo.atStartOfDay(zone).plusHours(9).toInstant().toEpochMilli()

        val workouts = listOf(
            WorkoutSession(
                id = 1L,
                title = "Push",
                status = WorkoutSessionStatus.COMPLETED,
                startedAtEpochMs = twoDaysAgoMs,
                activeDurationSeconds = 1800
            ),
            WorkoutSession(
                id = 2L,
                title = "Pull",
                status = WorkoutSessionStatus.COMPLETED,
                startedAtEpochMs = todayMs,
                activeDurationSeconds = 2400
            ),
            WorkoutSession(
                id = 3L,
                title = "Interrupted",
                status = WorkoutSessionStatus.CANCELLED,
                startedAtEpochMs = todayMs,
                activeDurationSeconds = 300
            )
        )

        val focus = listOf(
            FocusSession(
                id = 1L,
                startedAtEpochMs = todayMs,
                targetDurationSeconds = 3000,
                subjectTag = "DSA",
                status = FocusSessionStatus.COMPLETED,
                localDate = today.toString(),
                creditedSeconds = 720
            ),
            FocusSession(
                id = 2L,
                startedAtEpochMs = twoDaysAgoMs,
                targetDurationSeconds = 1500,
                subjectTag = "",
                status = FocusSessionStatus.COMPLETED,
                localDate = twoDaysAgo.toString(),
                creditedSeconds = 300
            ),
            FocusSession(
                id = 3L,
                startedAtEpochMs = todayMs,
                targetDurationSeconds = 1500,
                subjectTag = "DSA",
                status = FocusSessionStatus.INTERRUPTED,
                localDate = today.toString(),
                creditedSeconds = 0
            )
        )

        val ledger = listOf(
            CreditLedgerEntry(
                id = 1L,
                referenceId = "w:2",
                type = LedgerTransactionType.EARN_WORKOUT,
                amountSeconds = 1200,
                balanceAfterSeconds = 1200,
                activityLabel = "Pull",
                localDate = today.toString(),
                createdAtEpochMs = todayMs
            ),
            CreditLedgerEntry(
                id = 2L,
                referenceId = "f:1",
                type = LedgerTransactionType.EARN_FOCUS,
                amountSeconds = 720,
                balanceAfterSeconds = 1920,
                activityLabel = "DSA",
                localDate = today.toString(),
                createdAtEpochMs = todayMs
            ),
            CreditLedgerEntry(
                id = 3L,
                referenceId = "s:1",
                type = LedgerTransactionType.SPEND_APP,
                amountSeconds = -600,
                balanceAfterSeconds = 1320,
                activityLabel = "Video",
                appPackageName = "com.video",
                appLabel = "Video",
                localDate = today.toString(),
                createdAtEpochMs = todayMs
            ),
            CreditLedgerEntry(
                id = 4L,
                referenceId = "exp:1",
                type = LedgerTransactionType.EXPIRY,
                amountSeconds = -120,
                balanceAfterSeconds = 1200,
                activityLabel = "Midnight reset",
                localDate = twoDaysAgo.toString(),
                createdAtEpochMs = twoDaysAgoMs
            )
        )

        val usage = listOf(
            AppUsageDaily(
                packageName = "com.video",
                appLabel = "Video",
                localDate = today.toString(),
                foregroundSeconds = 600,
                launchCount = 3,
                lastUsedEpochMs = todayMs
            ),
            AppUsageDaily(
                packageName = "com.video",
                appLabel = "Video",
                localDate = twoDaysAgo.toString(),
                foregroundSeconds = 800,
                launchCount = 4,
                lastUsedEpochMs = twoDaysAgoMs
            )
        )

        val tasks = listOf(
            FocusTask(id = 1L, title = "P1", priority = TaskPriority.HIGH, isCompleted = true, priorityForDate = today.toString()),
            FocusTask(id = 2L, title = "P2", priority = TaskPriority.HIGH, isCompleted = true, priorityForDate = today.toString()),
            FocusTask(id = 3L, title = "P3", priority = TaskPriority.HIGH, isCompleted = true, priorityForDate = today.toString())
        )

        val snapshot = AnalyticsCalculator.calculate(
            today = today,
            windowDays = 7,
            workouts = workouts,
            focusSessions = focus,
            ledgerEntries = ledger,
            appUsage = usage,
            restDays = emptyList<RestDay>(),
            tasks = tasks,
            sleepLogs = listOf(SleepLogRecord(today.toString(), completed = true, updatedAtEpochMs = todayMs)),
            zoneId = zone
        )

        assertEquals(2, snapshot.totalWorkoutsInWindow)
        assertEquals(4500, snapshot.totalFocusSecondsInWindow)
        assertEquals(listOf("DSA", "General"), snapshot.focusBySubject.map { it.subject })
        assertEquals(1920, snapshot.totalCreditsEarnedSeconds)
        assertEquals(600, snapshot.totalCreditsSpentSeconds)
        assertEquals(120, snapshot.totalCreditsExpiredSeconds)
        assertEquals(1400, snapshot.totalAppUsageSeconds)
        assertEquals(200, snapshot.averageDailyAppUsageSeconds)
        assertEquals(1, snapshot.topAppUsage.size)
        assertEquals(7, snapshot.topAppUsage.first().totalLaunches)
        assertEquals(7, snapshot.dailyScoreTrend.size)
        assertEquals(100, snapshot.dailyScoreTrend.last().totalScore)
    }
}
