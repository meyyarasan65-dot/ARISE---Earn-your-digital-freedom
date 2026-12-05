package com.arise.app.domain.progress

import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.LevelMilestone
import com.arise.app.domain.model.PersonalRecord
import com.arise.app.domain.model.RestDay
import com.arise.app.domain.model.WorkoutSession
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ProgressCalculatorsTest {

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 5)

    private fun epochFor(date: LocalDate): Long =
        date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

    private fun workoutOn(id: Long, date: LocalDate, setCount: Int = 2): WorkoutSessionWithSets {
        val sets = (1..setCount).map { order ->
            WorkoutSet(
                id = order.toLong(),
                sessionId = id,
                exerciseId = 1L,
                exerciseName = "Push-ups",
                category = ExerciseCategory.CHEST,
                trackingType = ExerciseTrackingType.REPS,
                setOrder = order,
                repsOrSeconds = 15,
                completedAtEpochMs = epochFor(date)
            )
        }
        return WorkoutSessionWithSets(
            session = WorkoutSession(
                id = id,
                title = "Session $id",
                status = WorkoutSessionStatus.COMPLETED,
                startedAtEpochMs = epochFor(date),
                activeDurationSeconds = 600
            ),
            sets = sets
        )
    }

    @Test
    fun `xp and level milestones accumulate from workouts, focus, priorities, missions, and PRs`() {
        val workouts = listOf(workoutOn(1, today, setCount = 4)) // 100 + 20 = 120 XP
        val focus = listOf(
            FocusSession(1, 100, 200, 50 * 60, 50 * 60, null, null, null, "DSA", false, emptySet(), FocusSessionStatus.COMPLETED, today.toString(), 720)
        ) // 50 + 50 = 100 XP
        val tasks = listOf(
            FocusTask(1, "T1", isCompleted = true, priorityForDate = today.toString()),
            FocusTask(2, "T2", isCompleted = true, priorityForDate = today.toString()),
            FocusTask(3, "T3", isCompleted = true, priorityForDate = today.toString())
        ) // 3 * 30 = 90 XP + 3 missions * 40 = 120 XP
        val prs = listOf(
            PersonalRecord(exerciseId = 1L, bestSingleSetReps = 20, bestTotalReps = 60)
        ) // 2 * 50 = 100 XP

        val summary = ProgressCalculators.calculateXp(
            completedWorkouts = workouts,
            focusSessions = focus,
            tasks = tasks,
            restDays = emptyList(),
            personalRecords = prs,
            today = today,
            zoneId = zone
        )

        assertEquals(120, summary.todayWorkoutXp)
        // 120 + 100 + 90 + 100 + 120 = 530 XP -> Consistent (Lv 2)
        assertEquals(530, summary.totalXp)
        assertEquals(LevelMilestone.CONSISTENT, summary.milestone)
    }

    @Test
    fun `consistency streak counts rest days and preserves active yesterday until missed`() {
        val workouts = listOf(
            workoutOn(1, today.minusDays(3)),
            workoutOn(2, today.minusDays(1))
        )
        val restDays = listOf(
            RestDay(localDate = today.minusDays(2).toString())
        )

        // Today pending, but yesterday..3 days ago were consistent -> 3 day streak
        assertEquals(
            3,
            ProgressCalculators.calculateStreakDays(today, workouts, restDays, zone)
        )

        // Add workout today -> 4 day streak
        val withToday = workouts + workoutOn(3, today)
        assertEquals(
            4,
            ProgressCalculators.calculateStreakDays(today, withToday, restDays, zone)
        )

        // Gap on yesterday & today -> 0 streak
        assertEquals(
            0,
            ProgressCalculators.calculateStreakDays(
                today = today,
                completedWorkouts = listOf(workoutOn(1, today.minusDays(2))),
                restDays = emptyList(),
                zoneId = zone
            )
        )
    }

    @Test
    fun `daily score sums 25 per pillar and computes rolling weekly and monthly averages`() {
        val yesterday = today.minusDays(1)
        val workouts = listOf(workoutOn(1, today))
        val restDays = listOf(RestDay(yesterday.toString())) // yesterday: rest (25) = 25
        val focus = listOf(
            FocusSession(1, 100, 200, 1500, 1500, null, null, null, "AI", false, emptySet(), FocusSessionStatus.COMPLETED, today.toString(), 300)
        )
        val tasks = listOf(
            FocusTask(1, "A", isCompleted = true, priorityForDate = today.toString()),
            FocusTask(2, "B", isCompleted = true, priorityForDate = today.toString()),
            FocusTask(3, "C", isCompleted = true, priorityForDate = today.toString())
        )
        val sleepDone = setOf(today, yesterday) // yesterday: 25 + 25 = 50; today: 100

        val (todayScore, weeklyAvg, monthlyAvg) = ProgressCalculators.calculateDailyScoreAndAverages(
            today = today,
            completedWorkouts = workouts,
            restDays = restDays,
            focusSessions = focus,
            tasks = tasks,
            sleepDoneDates = sleepDone,
            zoneId = zone
        )

        assertEquals(100, todayScore.totalScore)
        assertEquals(75, weeklyAvg) // (100 + 50) / 2
        assertEquals(75, monthlyAvg)
    }
}
