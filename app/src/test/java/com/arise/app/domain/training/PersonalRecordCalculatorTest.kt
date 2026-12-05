package com.arise.app.domain.training

import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalRecordCalculatorTest {

    @Test
    fun `computes best single set and best session total for reps exercise`() {
        val sets = listOf(
            WorkoutSet(1, 10L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 15, 1000L),
            WorkoutSet(2, 10L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 2, 15, 2000L),
            WorkoutSet(3, 11L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 20, 3000L),
            WorkoutSet(4, 11L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 2, 18, 4000L)
        )

        val pr = PersonalRecordCalculator.calculateForExercise(
            exerciseId = 1L,
            trackingType = ExerciseTrackingType.REPS,
            completedSets = sets,
            nowEpochMs = 5000L
        )

        assertNotNull(pr)
        assertEquals(20, pr!!.bestSingleSetReps)
        assertEquals(38, pr.bestTotalReps)
        assertEquals(11L, pr.bestSetSessionId)
        assertEquals(11L, pr.bestTotalSessionId)
    }

    @Test
    fun `computes longest duration for timed exercise`() {
        val sets = listOf(
            WorkoutSet(1, 20L, 6L, "Plank", ExerciseCategory.CORE, ExerciseTrackingType.DURATION_SECONDS, 1, 45, 1000L),
            WorkoutSet(2, 21L, 6L, "Plank", ExerciseCategory.CORE, ExerciseTrackingType.DURATION_SECONDS, 1, 75, 2000L)
        )

        val pr = PersonalRecordCalculator.calculateForExercise(
            exerciseId = 6L,
            trackingType = ExerciseTrackingType.DURATION_SECONDS,
            completedSets = sets,
            nowEpochMs = 3000L
        )

        assertNotNull(pr)
        assertEquals(75, pr!!.longestDurationSeconds)
        assertEquals(21L, pr.longestDurationSessionId)
    }

    @Test
    fun `returns null when no completed sets exist and flags candidate PRs`() {
        assertNull(
            PersonalRecordCalculator.calculateForExercise(
                exerciseId = 1L,
                trackingType = ExerciseTrackingType.REPS,
                completedSets = emptyList(),
                nowEpochMs = 1000L
            )
        )

        val pr = PersonalRecordCalculator.calculateForExercise(
            exerciseId = 1L,
            trackingType = ExerciseTrackingType.REPS,
            completedSets = listOf(
                WorkoutSet(1, 10L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 12, 1000L)
            ),
            nowEpochMs = 1000L
        )
        val beaten = PersonalRecordCalculator.evaluateCandidateSet(
            existing = pr,
            trackingType = ExerciseTrackingType.REPS,
            candidateValue = 15,
            sessionRunningTotalAfterAdd = 15
        )
        assertTrue(beaten.isBestSingleSetReps)
        assertTrue(beaten.isBestTotalReps)

        val notBeaten = PersonalRecordCalculator.evaluateCandidateSet(
            existing = pr,
            trackingType = ExerciseTrackingType.REPS,
            candidateValue = 10,
            sessionRunningTotalAfterAdd = 10
        )
        assertFalse(notBeaten.anyPr)
    }
}
