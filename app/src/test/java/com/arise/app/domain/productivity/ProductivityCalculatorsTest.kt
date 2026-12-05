package com.arise.app.domain.productivity

import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.model.WorkoutSession
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.wallet.InMemoryLedgerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ProductivityCalculatorsTest {

    private val today = LocalDate.of(2026, 12, 5)
    private val settings = WalletSettings()

    @Test
    fun `seeded focus rewards match presets and interrupted sessions earn nothing`() {
        val completed25 = FocusSession(
            id = 1L,
            startedAtEpochMs = 1_000L,
            endedAtEpochMs = 1_501_000L,
            targetDurationSeconds = 25 * 60,
            actualDurationSeconds = 25 * 60,
            subjectTag = "DSA",
            status = FocusSessionStatus.COMPLETED,
            localDate = today.toString()
        )
        val interrupted = completed25.copy(id = 2L, status = FocusSessionStatus.INTERRUPTED)

        val r25 = FocusRewardCalculator.calculate(completed25, 0, settings)
        assertNotNull(r25)
        assertEquals(5 * 60, r25!!.creditedSeconds)
        assertFalse(r25.capHit)

        assertEquals(
            12 * 60,
            FocusRewardCalculator.rawRewardForDurationSeconds(50 * 60, settings)
        )
        assertEquals(
            25 * 60,
            FocusRewardCalculator.rawRewardForDurationSeconds(90 * 60, settings)
        )
        assertNull(FocusRewardCalculator.calculate(interrupted, 0, settings))
    }

    @Test
    fun `daily focus cap limits focus credits and unique focus reference blocks duplicates`() {
        val engine = InMemoryLedgerEngine(
            WalletSettings(dailyFocusCapSeconds = 600) // 10 min focus cap
        )
        val s50 = FocusSession(
            id = 77L,
            startedAtEpochMs = 1_000L,
            endedAtEpochMs = 3_001_000L,
            targetDurationSeconds = 50 * 60,
            actualDurationSeconds = 50 * 60,
            subjectTag = "AI",
            status = FocusSessionStatus.COMPLETED,
            localDate = today.toString()
        )
        val calc = FocusRewardCalculator.calculate(s50, 0, engine.settings())!!
        assertTrue(calc.capHit)
        assertEquals(600, calc.creditedSeconds)

        assertTrue(
            engine.appendRaw(
                referenceId = "focus:${s50.id}",
                type = LedgerTransactionType.EARN_FOCUS,
                amountSeconds = calc.creditedSeconds,
                activityLabel = "Focus",
                localDate = today,
                epochMs = 4_000L
            )
        )
        assertFalse(
            engine.appendRaw(
                referenceId = "focus:${s50.id}",
                type = LedgerTransactionType.EARN_FOCUS,
                amountSeconds = calc.creditedSeconds,
                activityLabel = "Focus",
                localDate = today,
                epochMs = 5_000L
            )
        )
        assertEquals(600, engine.balanceSeconds())
    }

    @Test
    fun `focus stats summarize totals, best day, and subjects`() {
        val sessions = listOf(
            FocusSession(1, 100, 200, 1500, 1500, null, null, null, "DSA", false, emptySet(), FocusSessionStatus.COMPLETED, today.toString(), 300),
            FocusSession(2, 300, 400, 3000, 3000, null, null, null, "AI", false, emptySet(), FocusSessionStatus.COMPLETED, today.toString(), 720),
            FocusSession(3, 500, 600, 5400, 5400, null, null, null, "DSA", false, emptySet(), FocusSessionStatus.COMPLETED, today.minusDays(2).toString(), 1500),
            FocusSession(4, 700, 800, 1500, 600, null, null, null, "College", false, emptySet(), FocusSessionStatus.INTERRUPTED, today.toString(), 0)
        )

        val stats = FocusStatsCalculator.summarize(sessions, today)
        assertEquals(9900, stats.totalFocusSeconds)
        assertEquals(4500, stats.todayFocusSeconds)
        assertEquals(9900, stats.weeklyFocusSeconds)
        assertEquals(today.minusDays(2).toString(), stats.bestDayDate)
        assertEquals(5400, stats.bestDaySeconds)
        assertEquals("DSA", stats.subjectStats.first().subject)
        assertEquals(6900, stats.subjectStats.first().totalSeconds)
    }

    @Test
    fun `daily missions count rest day and require three completed priorities`() {
        val zone = ZoneId.of("UTC")
        val tasks = listOf(
            FocusTask(id = 1, title = "P1", isCompleted = true, priorityForDate = today.toString()),
            FocusTask(id = 2, title = "P2", isCompleted = true, priorityForDate = today.toString()),
            FocusTask(id = 3, title = "P3", isCompleted = false, priorityForDate = today.toString())
        )
        val focusCompleted = listOf(
            FocusSession(1, 100, 200, 1500, 1500, null, null, null, "DSA", false, emptySet(), FocusSessionStatus.COMPLETED, today.toString(), 300)
        )

        val partial = DailyMissionsCalculator.calculate(
            today = today,
            completedWorkouts = emptyList(),
            isRestDayToday = true,
            focusSessions = focusCompleted,
            tasks = tasks,
            zoneId = zone
        )
        assertTrue(partial.workoutOrRestDone)
        assertTrue(partial.focusSessionDone)
        assertFalse(partial.threePrioritiesDone)
        assertEquals(2, partial.completedMissionsCount)

        val done = DailyMissionsCalculator.calculate(
            today = today,
            completedWorkouts = listOf(
                WorkoutSessionWithSets(
                    WorkoutSession(1, "W", null, WorkoutSessionStatus.COMPLETED, today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()),
                    emptyList()
                )
            ),
            isRestDayToday = false,
            focusSessions = focusCompleted,
            tasks = tasks.map { it.copy(isCompleted = true) },
            zoneId = zone
        )
        assertTrue(done.workoutOrRestDone)
        assertTrue(done.threePrioritiesDone)
        assertEquals(3, done.completedMissionsCount)
    }
}
