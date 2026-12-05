package com.arise.app.domain.training

import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.model.WorkoutSet
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class HistoryGrouping {
    DAILY,
    WEEKLY
}

data class HistoryFilter(
    val category: ExerciseCategory? = null,
    val exerciseId: Long? = null,
    val exerciseName: String? = null
)

data class HistoryTotals(
    val sessionCount: Int = 0,
    val totalReps: Int = 0,
    val totalTimedSeconds: Int = 0,
    val totalDurationSeconds: Int = 0
)

data class HistoryPeriodGroup(
    val keyDate: LocalDate,
    val label: String,
    val sessions: List<WorkoutSessionWithSets>,
    val totals: HistoryTotals
)

data class HistoryAggregationResult(
    val totals: HistoryTotals,
    val groups: List<HistoryPeriodGroup>
)

object WorkoutHistoryAggregator {

    private val fullDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    fun aggregate(
        completedSessions: List<WorkoutSessionWithSets>,
        grouping: HistoryGrouping,
        filter: HistoryFilter,
        today: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): HistoryAggregationResult {
        val hasSetFilter = filter.category != null || filter.exerciseId != null || !filter.exerciseName.isNullOrBlank()

        val matching = completedSessions
            .asSequence()
            .filter { it.session.status == WorkoutSessionStatus.COMPLETED }
            .mapNotNull { item ->
                val matchingSets = if (!hasSetFilter) {
                    item.sets
                } else {
                    item.sets.filter { set -> matchesSet(set, filter) }
                }
                if (hasSetFilter && matchingSets.isEmpty()) {
                    null
                } else {
                    item to matchingSets
                }
            }
            .sortedByDescending { it.first.session.startedAtEpochMs }
            .toList()

        val overallTotals = computeTotals(matching)

        val groupedMap = linkedMapOf<LocalDate, MutableList<Pair<WorkoutSessionWithSets, List<WorkoutSet>>>>()
        for (pair in matching) {
            val sessionDate = Instant.ofEpochMilli(pair.first.session.startedAtEpochMs)
                .atZone(zoneId)
                .toLocalDate()
            val keyDate = when (grouping) {
                HistoryGrouping.DAILY -> sessionDate
                HistoryGrouping.WEEKLY -> sessionDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            }
            groupedMap.getOrPut(keyDate) { mutableListOf() }.add(pair)
        }

        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val groups = groupedMap.entries
            .sortedByDescending { it.key }
            .map { (keyDate, items) ->
                val label = when (grouping) {
                    HistoryGrouping.DAILY -> when (keyDate) {
                        today -> "Today"
                        today.minusDays(1) -> "Yesterday"
                        else -> keyDate.format(fullDateFormatter)
                    }
                    HistoryGrouping.WEEKLY -> when (keyDate) {
                        currentWeekStart -> "This week"
                        currentWeekStart.minusWeeks(1) -> "Last week"
                        else -> "${keyDate.format(shortDateFormatter)} – ${keyDate.plusDays(6).format(shortDateFormatter)}"
                    }
                }
                HistoryPeriodGroup(
                    keyDate = keyDate,
                    label = label,
                    sessions = items.map { it.first },
                    totals = computeTotals(items)
                )
            }

        return HistoryAggregationResult(
            totals = overallTotals,
            groups = groups
        )
    }

    private fun matchesSet(set: WorkoutSet, filter: HistoryFilter): Boolean {
        if (filter.category != null && set.category != filter.category) return false
        val hasExerciseFilter = filter.exerciseId != null || !filter.exerciseName.isNullOrBlank()
        if (!hasExerciseFilter) return true
        if (filter.exerciseId != null && set.exerciseId == filter.exerciseId) return true
        return !filter.exerciseName.isNullOrBlank() &&
            set.exerciseName.equals(filter.exerciseName, ignoreCase = true)
    }

    private fun computeTotals(
        items: List<Pair<WorkoutSessionWithSets, List<WorkoutSet>>>
    ): HistoryTotals {
        var totalReps = 0
        var totalTimedSeconds = 0
        var totalDurationSeconds = 0

        for ((sessionWithSets, setsForTotals) in items) {
            totalDurationSeconds += sessionWithSets.session.activeDurationSeconds
            for (set in setsForTotals) {
                when (set.trackingType) {
                    ExerciseTrackingType.REPS -> totalReps += set.repsOrSeconds
                    ExerciseTrackingType.DURATION_SECONDS -> totalTimedSeconds += set.repsOrSeconds
                }
            }
        }

        return HistoryTotals(
            sessionCount = items.size,
            totalReps = totalReps,
            totalTimedSeconds = totalTimedSeconds,
            totalDurationSeconds = totalDurationSeconds
        )
    }
}
