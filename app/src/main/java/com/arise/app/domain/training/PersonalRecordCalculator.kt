package com.arise.app.domain.training

import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.PersonalRecord
import com.arise.app.domain.model.WorkoutSet

data class LivePrFlags(
    val isBestSingleSetReps: Boolean = false,
    val isBestTotalReps: Boolean = false,
    val isLongestDuration: Boolean = false
) {
    val anyPr: Boolean
        get() = isBestSingleSetReps || isBestTotalReps || isLongestDuration
}

object PersonalRecordCalculator {

    /**
     * Computes full personal records for [exerciseId] from all sets belonging to COMPLETED sessions.
     */
    fun calculateForExercise(
        exerciseId: Long,
        trackingType: ExerciseTrackingType,
        completedSets: List<WorkoutSet>,
        nowEpochMs: Long
    ): PersonalRecord? {
        if (completedSets.isEmpty()) return null

        return when (trackingType) {
            ExerciseTrackingType.REPS -> {
                var bestSet = 0
                var bestSetSessionId: Long? = null
                val totalsBySession = mutableMapOf<Long, Int>()

                for (set in completedSets) {
                    if (set.repsOrSeconds > bestSet) {
                        bestSet = set.repsOrSeconds
                        bestSetSessionId = set.sessionId
                    }
                    totalsBySession[set.sessionId] =
                        (totalsBySession[set.sessionId] ?: 0) + set.repsOrSeconds
                }

                val bestTotalEntry = totalsBySession.maxByOrNull { it.value }
                PersonalRecord(
                    exerciseId = exerciseId,
                    bestSingleSetReps = bestSet,
                    bestTotalReps = bestTotalEntry?.value ?: 0,
                    longestDurationSeconds = 0,
                    bestSetSessionId = bestSetSessionId,
                    bestTotalSessionId = bestTotalEntry?.key,
                    longestDurationSessionId = null,
                    updatedAtEpochMs = nowEpochMs
                )
            }

            ExerciseTrackingType.DURATION_SECONDS -> {
                var longest = 0
                var longestSessionId: Long? = null
                for (set in completedSets) {
                    if (set.repsOrSeconds > longest) {
                        longest = set.repsOrSeconds
                        longestSessionId = set.sessionId
                    }
                }
                PersonalRecord(
                    exerciseId = exerciseId,
                    bestSingleSetReps = 0,
                    bestTotalReps = 0,
                    longestDurationSeconds = longest,
                    bestSetSessionId = null,
                    bestTotalSessionId = null,
                    longestDurationSessionId = longestSessionId,
                    updatedAtEpochMs = nowEpochMs
                )
            }
        }
    }

    fun evaluateCandidateSet(
        existing: PersonalRecord?,
        trackingType: ExerciseTrackingType,
        candidateValue: Int,
        sessionRunningTotalAfterAdd: Int
    ): LivePrFlags {
        if (candidateValue <= 0) return LivePrFlags()
        return when (trackingType) {
            ExerciseTrackingType.REPS -> LivePrFlags(
                isBestSingleSetReps = candidateValue > (existing?.bestSingleSetReps ?: 0),
                isBestTotalReps = sessionRunningTotalAfterAdd > (existing?.bestTotalReps ?: 0)
            )
            ExerciseTrackingType.DURATION_SECONDS -> LivePrFlags(
                isLongestDuration = candidateValue > (existing?.longestDurationSeconds ?: 0)
            )
        }
    }
}
