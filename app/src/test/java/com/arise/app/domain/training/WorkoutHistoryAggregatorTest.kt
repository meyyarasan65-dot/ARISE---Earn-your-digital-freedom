package com.arise.app.domain.training

import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.WorkoutSession
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WorkoutHistoryAggregatorTest {

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 5)

    private fun epochFor(date: LocalDate, hour: Int = 10): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `daily and weekly grouping compute accurate totals and exclude incomplete sessions`() {
        val completedToday = WorkoutSessionWithSets(
            session = WorkoutSession(
                id = 1L,
                title = "Morning",
                status = WorkoutSessionStatus.COMPLETED,
                startedAtEpochMs = epochFor(today),
                activeDurationSeconds = 600
            ),
            sets = listOf(
                WorkoutSet(1, 1L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 20, epochFor(today)),
                WorkoutSet(2, 1L, 6L, "Plank", ExerciseCategory.CORE, ExerciseTrackingType.DURATION_SECONDS, 2, 45, epochFor(today))
            )
        )
        val completedYesterday = WorkoutSessionWithSets(
            session = WorkoutSession(
                id = 2L,
                title = "Legs",
                status = WorkoutSessionStatus.COMPLETED,
                startedAtEpochMs = epochFor(today.minusDays(1)),
                activeDurationSeconds = 900
            ),
            sets = listOf(
                WorkoutSet(3, 2L, 5L, "Squats", ExerciseCategory.LEGS, ExerciseTrackingType.REPS, 1, 30, epochFor(today.minusDays(1)))
            )
        )
        val draftCancelled = WorkoutSessionWithSets(
            session = WorkoutSession(
                id = 3L,
                title = "Cancelled",
                status = WorkoutSessionStatus.CANCELLED,
                startedAtEpochMs = epochFor(today),
                activeDurationSeconds = 120
            ),
            sets = listOf(
                WorkoutSet(4, 3L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 50, epochFor(today))
            )
        )

        val daily = WorkoutHistoryAggregator.aggregate(
            completedSessions = listOf(completedToday, completedYesterday, draftCancelled),
            grouping = HistoryGrouping.DAILY,
            filter = HistoryFilter(),
            today = today,
            zoneId = zone
        )
        assertEquals(2, daily.totals.sessionCount)
        assertEquals(50, daily.totals.totalReps)
        assertEquals(45, daily.totals.totalTimedSeconds)
        assertEquals(1500, daily.totals.totalDurationSeconds)
        assertEquals(listOf("Today", "Yesterday"), daily.groups.map { it.label })

        val filteredByChest = WorkoutHistoryAggregator.aggregate(
            completedSessions = listOf(completedToday, completedYesterday),
            grouping = HistoryGrouping.WEEKLY,
            filter = HistoryFilter(category = ExerciseCategory.CHEST),
            today = today,
            zoneId = zone
        )
        assertEquals(1, filteredByChest.totals.sessionCount)
        assertEquals(20, filteredByChest.totals.totalReps)
        assertEquals(0, filteredByChest.totals.totalTimedSeconds)
        assertEquals("This week", filteredByChest.groups.single().label)
    }

    @Test
    fun `muscle group status marks untouched groups after threshold days`() {
        val sessions = listOf(
            WorkoutSessionWithSets(
                session = WorkoutSession(
                    id = 1L,
                    title = "Push",
                    status = WorkoutSessionStatus.COMPLETED,
                    startedAtEpochMs = epochFor(today),
                    activeDurationSeconds = 300
                ),
                sets = listOf(
                    WorkoutSet(1, 1L, 1L, "Push-ups", ExerciseCategory.CHEST, ExerciseTrackingType.REPS, 1, 15, epochFor(today))
                )
            ),
            WorkoutSessionWithSets(
                session = WorkoutSession(
                    id = 2L,
                    title = "Old Back",
                    status = WorkoutSessionStatus.COMPLETED,
                    startedAtEpochMs = epochFor(today.minusDays(6)),
                    activeDurationSeconds = 300
                ),
                sets = listOf(
                    WorkoutSet(2, 2L, 2L, "Pull-ups", ExerciseCategory.BACK, ExerciseTrackingType.REPS, 1, 8, epochFor(today.minusDays(6)))
                )
            )
        )

        val statuses = MuscleGroupStatusCalculator.calculate(sessions, today, zone)
        val chest = statuses.first { it.category == ExerciseCategory.CHEST }
        val back = statuses.first { it.category == ExerciseCategory.BACK }
        val legs = statuses.first { it.category == ExerciseCategory.LEGS }

        assertFalse(chest.needsAttention)
        assertEquals("Trained today", chest.statusText)

        assertTrue(back.needsAttention)
        assertEquals(6, back.daysSinceLastTrained)

        assertTrue(legs.needsAttention)
        assertEquals(null, legs.lastTrainedDate)
    }
}
