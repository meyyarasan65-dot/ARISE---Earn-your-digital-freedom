package com.arise.app.data.db

import androidx.room.withTransaction
import com.arise.app.data.db.entity.ExerciseEntity
import com.arise.app.data.db.entity.RoutineEntity
import com.arise.app.data.db.entity.RoutineExerciseEntity
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AriseDatabaseSeeder @Inject constructor(
    private val database: AriseDatabase
) {
    suspend fun seedIfEmpty(nowEpochMs: Long) {
        val exerciseDao = database.exerciseDao()
        if (exerciseDao.count() > 0) return

        database.withTransaction {
            if (exerciseDao.count() > 0) return@withTransaction
            val starterExercises = listOf(
                ExerciseEntity(
                    name = "Push-ups",
                    category = ExerciseCategory.CHEST,
                    trackingType = ExerciseTrackingType.REPS,
                    targetSets = 3,
                    targetRepsOrSeconds = 15,
                    restSeconds = 60,
                    creditSecondsPerUnit = 30,
                    notes = "Chest to floor, full lockout.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                ),
                ExerciseEntity(
                    name = "Pull-ups",
                    category = ExerciseCategory.BACK,
                    trackingType = ExerciseTrackingType.REPS,
                    targetSets = 3,
                    targetRepsOrSeconds = 8,
                    restSeconds = 90,
                    creditSecondsPerUnit = 45,
                    notes = "Controlled descent from dead hang.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                ),
                ExerciseEntity(
                    name = "Pike push-ups",
                    category = ExerciseCategory.SHOULDERS,
                    trackingType = ExerciseTrackingType.REPS,
                    targetSets = 3,
                    targetRepsOrSeconds = 10,
                    restSeconds = 60,
                    creditSecondsPerUnit = 30,
                    notes = "Keep hips stacked high.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                ),
                ExerciseEntity(
                    name = "Diamond push-ups",
                    category = ExerciseCategory.ARMS,
                    trackingType = ExerciseTrackingType.REPS,
                    targetSets = 3,
                    targetRepsOrSeconds = 12,
                    restSeconds = 60,
                    creditSecondsPerUnit = 35,
                    notes = "Elbows tucked close to ribs.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                ),
                ExerciseEntity(
                    name = "Bodyweight squats",
                    category = ExerciseCategory.LEGS,
                    trackingType = ExerciseTrackingType.REPS,
                    targetSets = 3,
                    targetRepsOrSeconds = 20,
                    restSeconds = 60,
                    creditSecondsPerUnit = 20,
                    notes = "Hip crease below parallel.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                ),
                ExerciseEntity(
                    name = "Plank",
                    category = ExerciseCategory.CORE,
                    trackingType = ExerciseTrackingType.DURATION_SECONDS,
                    targetSets = 3,
                    targetRepsOrSeconds = 45,
                    restSeconds = 45,
                    creditSecondsPerUnit = 2,
                    notes = "Brace core, neutral spine.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                ),
                ExerciseEntity(
                    name = "Burpees",
                    category = ExerciseCategory.FULL_BODY,
                    trackingType = ExerciseTrackingType.REPS,
                    targetSets = 3,
                    targetRepsOrSeconds = 12,
                    restSeconds = 75,
                    creditSecondsPerUnit = 35,
                    notes = "Steady breathing rhythm.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                ),
                ExerciseEntity(
                    name = "Jumping jacks",
                    category = ExerciseCategory.CARDIO,
                    trackingType = ExerciseTrackingType.DURATION_SECONDS,
                    targetSets = 3,
                    targetRepsOrSeconds = 60,
                    restSeconds = 45,
                    creditSecondsPerUnit = 2,
                    notes = "Light on the balls of your feet.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                )
            )
            val ids = exerciseDao.insertAll(starterExercises)
            val routineId = database.routineDao().insertRoutine(
                RoutineEntity(
                    name = "Full Body Starter",
                    notes = "Quick 3-movement bodyweight routine.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                )
            )
            // Push-ups (0), Bodyweight squats (4), Plank (5)
            val starterRoutineItems = listOf(
                RoutineExerciseEntity(
                    routineId = routineId,
                    exerciseId = ids[0],
                    sortOrder = 0
                ),
                RoutineExerciseEntity(
                    routineId = routineId,
                    exerciseId = ids[4],
                    sortOrder = 1
                ),
                RoutineExerciseEntity(
                    routineId = routineId,
                    exerciseId = ids[5],
                    sortOrder = 2
                )
            )
            database.routineDao().insertRoutineExercises(starterRoutineItems)
        }
    }
}
