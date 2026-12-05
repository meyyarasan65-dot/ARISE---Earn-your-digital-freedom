package com.arise.app.data.training

import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.db.AriseDatabaseSeeder
import com.arise.app.data.db.dao.ExerciseDao
import com.arise.app.data.db.dao.PersonalRecordDao
import com.arise.app.data.db.entity.ExerciseEntity
import com.arise.app.data.db.entity.PersonalRecordEntity
import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.PersonalRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExerciseRepository @Inject constructor(
    private val exerciseDao: ExerciseDao,
    private val personalRecordDao: PersonalRecordDao,
    private val seeder: AriseDatabaseSeeder,
    private val clock: MonotonicClock
) {
    fun observeExercises(): Flow<List<Exercise>> =
        exerciseDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observePersonalRecords(): Flow<Map<Long, PersonalRecord>> =
        personalRecordDao.observeAll().map { list ->
            list.associate { it.exerciseId to it.toDomain() }
        }

    suspend fun ensureSeeded() {
        seeder.seedIfEmpty(clock.wallTimeMs())
    }

    suspend fun saveExercise(exercise: Exercise): Long {
        val now = clock.wallTimeMs()
        return if (exercise.id == 0L) {
            exerciseDao.insert(
                ExerciseEntity(
                    name = exercise.name.trim(),
                    category = exercise.category,
                    trackingType = exercise.trackingType,
                    targetSets = exercise.targetSets.coerceAtLeast(1),
                    targetRepsOrSeconds = exercise.targetRepsOrSeconds.coerceAtLeast(1),
                    restSeconds = exercise.restSeconds.coerceAtLeast(5),
                    creditSecondsPerUnit = exercise.creditSecondsPerUnit.coerceAtLeast(0),
                    notes = exercise.notes.trim(),
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            )
        } else {
            val existing = exerciseDao.getById(exercise.id)
            exerciseDao.update(
                ExerciseEntity(
                    id = exercise.id,
                    name = exercise.name.trim(),
                    category = exercise.category,
                    trackingType = exercise.trackingType,
                    targetSets = exercise.targetSets.coerceAtLeast(1),
                    targetRepsOrSeconds = exercise.targetRepsOrSeconds.coerceAtLeast(1),
                    restSeconds = exercise.restSeconds.coerceAtLeast(5),
                    creditSecondsPerUnit = exercise.creditSecondsPerUnit.coerceAtLeast(0),
                    notes = exercise.notes.trim(),
                    createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                    updatedAtEpochMs = now
                )
            )
            exercise.id
        }
    }

    suspend fun deleteExercise(id: Long) {
        exerciseDao.deleteById(id)
    }
}

internal fun ExerciseEntity.toDomain(): Exercise = Exercise(
    id = id,
    name = name,
    category = category,
    trackingType = trackingType,
    targetSets = targetSets,
    targetRepsOrSeconds = targetRepsOrSeconds,
    restSeconds = restSeconds,
    creditSecondsPerUnit = creditSecondsPerUnit,
    notes = notes
)

internal fun PersonalRecordEntity.toDomain(): PersonalRecord = PersonalRecord(
    exerciseId = exerciseId,
    bestSingleSetReps = bestSingleSetReps,
    bestTotalReps = bestTotalReps,
    longestDurationSeconds = longestDurationSeconds,
    bestSetSessionId = bestSetSessionId,
    bestTotalSessionId = bestTotalSessionId,
    longestDurationSessionId = longestDurationSessionId,
    updatedAtEpochMs = updatedAtEpochMs
)
