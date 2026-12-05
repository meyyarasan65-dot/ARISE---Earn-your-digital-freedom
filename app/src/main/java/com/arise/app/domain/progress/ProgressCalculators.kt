package com.arise.app.domain.progress

import com.arise.app.domain.model.DailyMissionsStatus
import com.arise.app.domain.model.DailyScoreBreakdown
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.LevelMilestone
import com.arise.app.domain.model.PersonalRecord
import com.arise.app.domain.model.RestDay
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.model.XpSummary
import com.arise.app.domain.productivity.DailyMissionsCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class DashboardProgressSummary(
    val greeting: String,
    val formattedDate: String,
    val xp: XpSummary,
    val streakDays: Int,
    val todayScore: DailyScoreBreakdown,
    val weeklyAverageScore: Int,
    val monthlyAverageScore: Int,
    val todayWorkoutDurationSeconds: Int,
    val todayFocusSeconds: Int,
    val missions: DailyMissionsStatus,
    val todayPriorities: List<FocusTask>,
    val sleepRoutineDoneToday: Boolean,
    val todayReflection: String
)

object ProgressCalculators {

    fun greetingForHour(hourOfDay: Int): String = when (hourOfDay) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Good night"
    }

    fun calculateXp(
        completedWorkouts: List<WorkoutSessionWithSets>,
        focusSessions: List<FocusSession>,
        tasks: List<FocusTask>,
        restDays: List<RestDay>,
        personalRecords: Collection<PersonalRecord>,
        today: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): XpSummary {
        val completedWorkoutList = completedWorkouts.filter {
            it.session.status == WorkoutSessionStatus.COMPLETED
        }
        val completedFocusList = focusSessions.filter {
            it.status == FocusSessionStatus.COMPLETED
        }

        val workoutXpTotal = completedWorkoutList.sumOf { 100 + it.sets.size * 5 }
        val todayWorkoutXp = completedWorkoutList
            .filter {
                Instant.ofEpochMilli(it.session.startedAtEpochMs).atZone(zoneId).toLocalDate() == today
            }
            .sumOf { 100 + it.sets.size * 5 }

        val focusXpTotal = completedFocusList.sumOf { 50 + (it.targetDurationSeconds / 60) }
        val todayFocusXp = completedFocusList
            .filter { it.localDate == today.toString() }
            .sumOf { 50 + (it.targetDurationSeconds / 60) }

        val priorityXpTotal = tasks.count { !it.priorityForDate.isNullOrBlank() && it.isCompleted } * 30
        val todayPriorityXp = tasks.count {
            it.priorityForDate == today.toString() && it.isCompleted
        } * 30

        val prXpTotal = personalRecords.sumOf { pr ->
            var count = 0
            if (pr.bestSingleSetReps > 0) count++
            if (pr.bestTotalReps > 0) count++
            if (pr.longestDurationSeconds > 0) count++
            count * 50
        }

        val workoutDates = completedWorkoutList.map {
            Instant.ofEpochMilli(it.session.startedAtEpochMs).atZone(zoneId).toLocalDate()
        }.toSet()
        val restDates = restDays.mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }.toSet()
        val focusDates = completedFocusList.mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }.toSet()
        val priorityDates = tasks.mapNotNull { it.priorityForDate?.let { d -> runCatching { LocalDate.parse(d) }.getOrNull() } }.toSet()

        val allMissionDates = workoutDates + restDates + focusDates + priorityDates
        var missionXpTotal = 0
        var todayMissionXp = 0
        for (date in allMissionDates) {
            val status = DailyMissionsCalculator.calculate(
                today = date,
                completedWorkouts = completedWorkoutList,
                isRestDayToday = date in restDates,
                focusSessions = completedFocusList,
                tasks = tasks,
                zoneId = zoneId
            )
            val dayMissionXp = status.completedMissionsCount * 40
            missionXpTotal += dayMissionXp
            if (date == today) {
                todayMissionXp = dayMissionXp
            }
        }

        val totalXp = workoutXpTotal + focusXpTotal + priorityXpTotal + prXpTotal + missionXpTotal
        val todayTotalXp = todayWorkoutXp + todayFocusXp + todayPriorityXp + todayMissionXp

        return XpSummary(
            totalXp = totalXp,
            todayWorkoutXp = todayWorkoutXp,
            todayTotalXp = todayTotalXp,
            milestone = LevelMilestone.fromXp(totalXp)
        )
    }

    fun calculateStreakDays(
        today: LocalDate,
        completedWorkouts: List<WorkoutSessionWithSets>,
        restDays: List<RestDay>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        val workoutDates = completedWorkouts
            .asSequence()
            .filter { it.session.status == WorkoutSessionStatus.COMPLETED }
            .map { Instant.ofEpochMilli(it.session.startedAtEpochMs).atZone(zoneId).toLocalDate() }
            .toSet()
        val restDates = restDays
            .mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }
            .toSet()

        val consistentDates = workoutDates + restDates
        if (consistentDates.isEmpty()) return 0

        var cursor = if (today in consistentDates) today else today.minusDays(1)
        var streak = 0
        while (cursor in consistentDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun scoreForDate(
        date: LocalDate,
        workoutDates: Set<LocalDate>,
        restDates: Set<LocalDate>,
        focusDates: Set<LocalDate>,
        tasks: List<FocusTask>,
        sleepDoneDates: Set<LocalDate>
    ): DailyScoreBreakdown {
        val dateStr = date.toString()
        val workoutPts = if (date in workoutDates || date in restDates) 25 else 0
        val focusPts = if (date in focusDates) 25 else 0
        val pinned = tasks.filter { it.priorityForDate == dateStr }
        val priorityPts = if (pinned.size >= 3 && pinned.all { it.isCompleted }) 25 else 0
        val sleepPts = if (date in sleepDoneDates) 25 else 0

        return DailyScoreBreakdown(
            localDate = dateStr,
            workoutOrRestPoints = workoutPts,
            focusOrStudyPoints = focusPts,
            threePrioritiesPoints = priorityPts,
            sleepRoutinePoints = sleepPts
        )
    }

    fun calculateDailyScoreAndAverages(
        today: LocalDate,
        completedWorkouts: List<WorkoutSessionWithSets>,
        restDays: List<RestDay>,
        focusSessions: List<FocusSession>,
        tasks: List<FocusTask>,
        sleepDoneDates: Set<LocalDate>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Triple<DailyScoreBreakdown, Int, Int> {
        val workoutDates = completedWorkouts
            .asSequence()
            .filter { it.session.status == WorkoutSessionStatus.COMPLETED }
            .map { Instant.ofEpochMilli(it.session.startedAtEpochMs).atZone(zoneId).toLocalDate() }
            .toSet()
        val restDates = restDays.mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }.toSet()
        val focusDates = focusSessions
            .asSequence()
            .filter { it.status == FocusSessionStatus.COMPLETED }
            .mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }
            .toSet()
        val priorityDates = tasks.mapNotNull { it.priorityForDate?.let { d -> runCatching { LocalDate.parse(d) }.getOrNull() } }.toSet()

        val allDates = workoutDates + restDates + focusDates + priorityDates + sleepDoneDates
        val earliestDate = allDates.minOrNull() ?: today

        val todayBreakdown = scoreForDate(today, workoutDates, restDates, focusDates, tasks, sleepDoneDates)

        fun avgOverLastNDays(n: Int): Int {
            val windowStart = today.minusDays((n - 1).toLong())
            val effectiveStart = if (earliestDate.isAfter(windowStart)) earliestDate else windowStart
            val dayCount = (ChronoUnit.DAYS.between(effectiveStart, today).toInt() + 1).coerceIn(1, n)
            var sum = 0
            for (offset in 0 until dayCount) {
                val d = today.minusDays(offset.toLong())
                sum += scoreForDate(d, workoutDates, restDates, focusDates, tasks, sleepDoneDates).totalScore
            }
            return sum / dayCount
        }

        return Triple(todayBreakdown, avgOverLastNDays(7), avgOverLastNDays(30))
    }
}
