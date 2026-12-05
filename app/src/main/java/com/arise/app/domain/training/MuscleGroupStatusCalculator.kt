package com.arise.app.domain.training

import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class MuscleGroupTrainingStatus(
    val category: ExerciseCategory,
    val lastTrainedDate: LocalDate?,
    val daysSinceLastTrained: Int?,
    val needsAttention: Boolean,
    val statusText: String
)

object MuscleGroupStatusCalculator {

    const val UNTOUCHED_THRESHOLD_DAYS = 5

    fun calculate(
        completedSessions: List<WorkoutSessionWithSets>,
        today: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<MuscleGroupTrainingStatus> {
        val latestByCategory = mutableMapOf<ExerciseCategory, LocalDate>()

        for (sessionWithSets in completedSessions) {
            if (sessionWithSets.session.status != WorkoutSessionStatus.COMPLETED) continue
            val sessionDate = Instant.ofEpochMilli(sessionWithSets.session.startedAtEpochMs)
                .atZone(zoneId)
                .toLocalDate()
            for (set in sessionWithSets.sets) {
                val prev = latestByCategory[set.category]
                if (prev == null || sessionDate.isAfter(prev)) {
                    latestByCategory[set.category] = sessionDate
                }
            }
        }

        return ExerciseCategory.entries.map { category ->
            val lastDate = latestByCategory[category]
            if (lastDate == null) {
                MuscleGroupTrainingStatus(
                    category = category,
                    lastTrainedDate = null,
                    daysSinceLastTrained = null,
                    needsAttention = true,
                    statusText = "Not logged yet — ready when you are."
                )
            } else {
                val days = ChronoUnit.DAYS.between(lastDate, today).toInt().coerceAtLeast(0)
                val needsAttention = days >= UNTOUCHED_THRESHOLD_DAYS
                val text = when {
                    days == 0 -> "Trained today"
                    days == 1 -> "Trained yesterday"
                    needsAttention -> "Untouched for $days days — good time to revisit."
                    else -> "$days days ago"
                }
                MuscleGroupTrainingStatus(
                    category = category,
                    lastTrainedDate = lastDate,
                    daysSinceLastTrained = days,
                    needsAttention = needsAttention,
                    statusText = text
                )
            }
        }
    }
}
