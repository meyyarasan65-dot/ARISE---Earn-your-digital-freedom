package com.arise.app.data.training

import androidx.room.withTransaction
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.db.AriseDatabase
import com.arise.app.data.db.dao.RoutineDao
import com.arise.app.data.db.dao.RoutineWithItemsRelation
import com.arise.app.data.db.entity.RoutineEntity
import com.arise.app.data.db.entity.RoutineExerciseEntity
import com.arise.app.domain.model.Routine
import com.arise.app.domain.model.RoutineExerciseItem
import com.arise.app.domain.model.RoutineWithExercises
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class RoutineExerciseInput(
    val exerciseId: Long,
    val overrideTargetSets: Int? = null,
    val overrideTargetRepsOrSeconds: Int? = null,
    val overrideRestSeconds: Int? = null
)

@Singleton
class RoutineRepository @Inject constructor(
    private val database: AriseDatabase,
    private val routineDao: RoutineDao,
    private val clock: MonotonicClock
) {
    fun observeRoutines(): Flow<List<RoutineWithExercises>> =
        routineDao.observeRoutinesWithItems().map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getRoutine(routineId: Long): RoutineWithExercises? =
        routineDao.getRoutineWithItems(routineId)?.toDomain()

    suspend fun saveRoutine(
        routine: Routine,
        items: List<RoutineExerciseInput>
    ): Long {
        val now = clock.wallTimeMs()
        return database.withTransaction {
            val routineId = if (routine.id == 0L) {
                routineDao.insertRoutine(
                    RoutineEntity(
                        name = routine.name.trim(),
                        notes = routine.notes.trim(),
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    )
                )
            } else {
                val existing = routineDao.getRoutineWithItems(routine.id)?.routine
                routineDao.updateRoutine(
                    RoutineEntity(
                        id = routine.id,
                        name = routine.name.trim(),
                        notes = routine.notes.trim(),
                        createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                        updatedAtEpochMs = now
                    )
                )
                routine.id
            }

            val entities = items.mapIndexed { index, item ->
                RoutineExerciseEntity(
                    routineId = routineId,
                    exerciseId = item.exerciseId,
                    sortOrder = index,
                    overrideTargetSets = item.overrideTargetSets,
                    overrideTargetRepsOrSeconds = item.overrideTargetRepsOrSeconds,
                    overrideRestSeconds = item.overrideRestSeconds
                )
            }
            routineDao.replaceRoutineExercises(routineId, entities)
            routineId
        }
    }

    suspend fun deleteRoutine(routineId: Long) {
        routineDao.deleteRoutineById(routineId)
    }
}

private fun RoutineWithItemsRelation.toDomain(): RoutineWithExercises {
    val ordered = items
        .sortedBy { it.routineExercise.sortOrder }
        .map { item ->
            RoutineExerciseItem(
                id = item.routineExercise.id,
                routineId = item.routineExercise.routineId,
                exercise = item.exercise.toDomain(),
                sortOrder = item.routineExercise.sortOrder,
                overrideTargetSets = item.routineExercise.overrideTargetSets,
                overrideTargetRepsOrSeconds = item.routineExercise.overrideTargetRepsOrSeconds,
                overrideRestSeconds = item.routineExercise.overrideRestSeconds
            )
        }
    return RoutineWithExercises(
        routine = Routine(
            id = routine.id,
            name = routine.name,
            notes = routine.notes
        ),
        items = ordered
    )
}
