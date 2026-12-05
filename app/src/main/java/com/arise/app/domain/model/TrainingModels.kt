package com.arise.app.domain.model

enum class ExerciseCategory(val displayName: String) {
    CHEST("Chest"),
    BACK("Back"),
    SHOULDERS("Shoulders"),
    ARMS("Arms"),
    LEGS("Legs"),
    CORE("Core"),
    FULL_BODY("Full body"),
    CARDIO("Cardio")
}

enum class ExerciseTrackingType(val displayName: String) {
    REPS("Reps"),
    DURATION_SECONDS("Timed (sec)")
}

enum class WorkoutSessionStatus {
    IN_PROGRESS,
    PAUSED,
    COMPLETED,
    CANCELLED
}

data class Exercise(
    val id: Long = 0L,
    val name: String,
    val category: ExerciseCategory,
    val trackingType: ExerciseTrackingType,
    val targetSets: Int,
    val targetRepsOrSeconds: Int,
    val restSeconds: Int,
    val creditSecondsPerUnit: Int = DEFAULT_CREDIT_SECONDS_PER_UNIT,
    val notes: String = ""
) {
    companion object {
        const val DEFAULT_CREDIT_SECONDS_PER_UNIT = 15
    }
}

data class Routine(
    val id: Long = 0L,
    val name: String,
    val notes: String = ""
)

data class RoutineExerciseItem(
    val id: Long = 0L,
    val routineId: Long,
    val exercise: Exercise,
    val sortOrder: Int,
    val overrideTargetSets: Int? = null,
    val overrideTargetRepsOrSeconds: Int? = null,
    val overrideRestSeconds: Int? = null
) {
    val effectiveTargetSets: Int
        get() = overrideTargetSets ?: exercise.targetSets

    val effectiveTargetRepsOrSeconds: Int
        get() = overrideTargetRepsOrSeconds ?: exercise.targetRepsOrSeconds

    val effectiveRestSeconds: Int
        get() = overrideRestSeconds ?: exercise.restSeconds
}

data class RoutineWithExercises(
    val routine: Routine,
    val items: List<RoutineExerciseItem>
)

data class WorkoutSession(
    val id: Long = 0L,
    val title: String,
    val routineId: Long? = null,
    val status: WorkoutSessionStatus,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long? = null,
    val activeDurationSeconds: Int = 0,
    val lastResumedElapsedMs: Long? = null,
    val accumulatedBeforeResumeSeconds: Int = 0,
    val notes: String = ""
)

data class WorkoutSet(
    val id: Long = 0L,
    val sessionId: Long,
    val exerciseId: Long?,
    val exerciseName: String,
    val category: ExerciseCategory,
    val trackingType: ExerciseTrackingType,
    val setOrder: Int,
    val repsOrSeconds: Int,
    val completedAtEpochMs: Long
)

data class WorkoutSessionWithSets(
    val session: WorkoutSession,
    val sets: List<WorkoutSet>
)

data class PersonalRecord(
    val exerciseId: Long,
    val bestSingleSetReps: Int = 0,
    val bestTotalReps: Int = 0,
    val longestDurationSeconds: Int = 0,
    val bestSetSessionId: Long? = null,
    val bestTotalSessionId: Long? = null,
    val longestDurationSessionId: Long? = null,
    val updatedAtEpochMs: Long = 0L
)
