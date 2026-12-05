package com.arise.app.domain.wallet

import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.ExpirationMode
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.model.WorkoutSession
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CreditLedgerTest {

    private val today = LocalDate.of(2026, 12, 5)

    private val pushUps = Exercise(
        id = 1L,
        name = "Push-ups",
        category = ExerciseCategory.CHEST,
        trackingType = ExerciseTrackingType.REPS,
        targetSets = 3,
        targetRepsOrSeconds = 15,
        restSeconds = 60,
        creditSecondsPerUnit = 30
    )

    private val plank = Exercise(
        id = 2L,
        name = "Plank",
        category = ExerciseCategory.CORE,
        trackingType = ExerciseTrackingType.DURATION_SECONDS,
        targetSets = 3,
        targetRepsOrSeconds = 45,
        restSeconds = 45,
        creditSecondsPerUnit = 2
    )

    private val exercisesById = mapOf(1L to pushUps, 2L to plank)

    private fun completedSession(
        id: Long,
        sets: List<WorkoutSet>
    ): WorkoutSessionWithSets = WorkoutSessionWithSets(
        session = WorkoutSession(
            id = id,
            title = "Morning",
            status = WorkoutSessionStatus.COMPLETED,
            startedAtEpochMs = 1_000L,
            endedAtEpochMs = 2_000L,
            activeDurationSeconds = 300
        ),
        sets = sets
    )

    @Test
    fun `balance always equals sum of all append-only ledger rows`() {
        val engine = InMemoryLedgerEngine()
        val session = completedSession(
            id = 10L,
            sets = listOf(
                WorkoutSet(1, 10L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 20, 1_500L),
                WorkoutSet(2, 10L, 2L, "Plank", ExerciseCategory.CORE, ExerciseTrackingType.DURATION_SECONDS, 2, 45, 1_800L)
            )
        )

        val reward = engine.awardWorkout(session, exercisesById, today, 2_000L)
        assertNotNull(reward)
        // 20 * 30s + 45 * 2s = 600 + 90 = 690s
        assertEquals(690, reward!!.creditedSeconds)
        assertEquals(690, engine.balanceSeconds())

        assertTrue(
            engine.appendRaw(
                referenceId = "spend:1",
                type = LedgerTransactionType.SPEND_APP,
                amountSeconds = -180,
                activityLabel = "YouTube",
                localDate = today,
                epochMs = 3_000L
            )
        )

        assertEquals(510, engine.balanceSeconds())
        assertEquals(engine.entries().sumOf { it.amountSeconds }, engine.balanceSeconds())
        assertEquals(listOf(690, 510), engine.entries().map { it.balanceAfterSeconds })
    }

    @Test
    fun `duplicate referenceId is rejected and never double-credits`() {
        val engine = InMemoryLedgerEngine()
        val session = completedSession(
            id = 42L,
            sets = listOf(
                WorkoutSet(1, 42L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 20, 1_500L)
            )
        )

        val first = engine.awardWorkout(session, exercisesById, today, 2_000L)
        val second = engine.awardWorkout(session, exercisesById, today, 2_500L)

        assertFalse(first!!.alreadyCredited)
        assertTrue(second!!.alreadyCredited)
        assertEquals(600, engine.balanceSeconds())
        assertEquals(1, engine.entries().size)
    }

    @Test
    fun `cancelled or incomplete workout yields no credits`() {
        val engine = InMemoryLedgerEngine()
        val cancelled = WorkoutSessionWithSets(
            session = WorkoutSession(
                id = 55L,
                title = "Cancelled",
                status = WorkoutSessionStatus.CANCELLED,
                startedAtEpochMs = 1_000L
            ),
            sets = listOf(
                WorkoutSet(1, 55L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 30, 1_500L)
            )
        )

        assertNull(engine.awardWorkout(cancelled, exercisesById, today, 2_000L))
        assertEquals(0, engine.balanceSeconds())
        assertTrue(engine.entries().isEmpty())
    }

    @Test
    fun `daily workout cap limits credited seconds and flags cap hit`() {
        val engine = InMemoryLedgerEngine(
            WalletSettings(dailyWorkoutCapSeconds = 900) // 15 min cap for test
        )
        val first = completedSession(
            id = 100L,
            sets = listOf(
                WorkoutSet(1, 100L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 20, 1_000L) // 600s
            )
        )
        val second = completedSession(
            id = 101L,
            sets = listOf(
                WorkoutSet(2, 101L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 20, 2_000L) // raw 600s, cap left 300s
            )
        )

        val r1 = engine.awardWorkout(first, exercisesById, today, 1_500L)!!
        val r2 = engine.awardWorkout(second, exercisesById, today, 2_500L)!!

        assertFalse(r1.capHit)
        assertEquals(600, r1.creditedSeconds)

        assertTrue(r2.capHit)
        assertEquals(600, r2.rawTotalSeconds)
        assertEquals(300, r2.creditedSeconds)
        assertEquals(900, engine.balanceSeconds())
    }

    @Test
    fun `midnight reset expires positive balance once per day and preserves override debt`() {
        val engine = InMemoryLedgerEngine(
            WalletSettings(
                expirationMode = ExpirationMode.MIDNIGHT_RESET,
                lastReconciledDate = today.toString()
            )
        )
        engine.appendRaw("workout:1", LedgerTransactionType.EARN_WORKOUT, 1200, "Workout", today, 1_000L)

        // Same day -> nothing expires
        assertEquals(0, engine.reconcileExpiry(today, 2_000L))
        assertEquals(1200, engine.balanceSeconds())

        // Next day -> expires full 1200s once
        val tomorrow = today.plusDays(1)
        assertEquals(1200, engine.reconcileExpiry(tomorrow, 3_000L))
        assertEquals(0, engine.balanceSeconds())
        assertEquals(0, engine.reconcileExpiry(tomorrow, 3_500L))

        // Negative override debt must not be wiped by midnight reset
        engine.appendRaw("override:1", LedgerTransactionType.OVERRIDE_DEBT, -300, "Override", tomorrow, 4_000L)
        assertEquals(0, engine.reconcileExpiry(tomorrow.plusDays(1), 5_000L))
        assertEquals(-300, engine.balanceSeconds())
    }

    @Test
    fun `capped carry over keeps up to maxCarryOverSeconds and expires excess`() {
        val engine = InMemoryLedgerEngine(
            WalletSettings(
                expirationMode = ExpirationMode.CAPPED_CARRY_OVER,
                maxCarryOverSeconds = 7200, // 120 min
                lastReconciledDate = today.toString()
            )
        )
        engine.appendRaw("workout:1", LedgerTransactionType.EARN_WORKOUT, 5400, "W1", today, 1_000L)
        engine.appendRaw("focus:1", LedgerTransactionType.EARN_FOCUS, 3600, "F1", today, 2_000L)
        // Balance is 9000s (150 min) -> excess is 1800s (30 min)

        val expired = engine.reconcileExpiry(today.plusDays(1), 3_000L)
        assertEquals(1800, expired)
        assertEquals(7200, engine.balanceSeconds())
    }
}
