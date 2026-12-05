package com.arise.app.data.training

import androidx.room.withTransaction
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.db.AriseDatabase
import com.arise.app.data.db.dao.ExerciseDao
import com.arise.app.data.db.dao.PersonalRecordDao
import com.arise.app.data.db.dao.RoutineDao
import com.arise.app.data.db.dao.WorkoutDao
import com.arise.app.data.db.dao.WorkoutSessionWithSetsRelation
import com.arise.app.data.db.entity.PersonalRecordEntity
import com.arise.app.data.db.entity.WorkoutSessionEntity
import com.arise.app.data.db.entity.WorkoutSetEntity
import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.WorkoutSession
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.model.WorkoutSet
import com.arise.app.domain.training.PersonalRecordCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class EditableWorkoutSetInput(
    val id: Long = 0L,
    val exerciseId: Long?,
    val exerciseName: String,
    val category: ExerciseCategory,
    val trackingType: ExerciseTrackingType,
    val repsOrSeconds: Int,
    val completedAtEpochMs: Long
)

@Singleton
class WorkoutRepository @Inject constructor(
    private val database: AriseDatabase,
    private val workoutDao: WorkoutDao,
    private val exerciseDao: ExerciseDao,
    private val routineDao: RoutineDao,
    private val personalRecordDao: PersonalRecordDao,
    private val clock: MonotonicClock
) {
    fun observeActiveSession(): Flow<WorkoutSessionWithSets?> =
        workoutDao.observeActiveSession().map { it?.toDomain() }

    fun observeCompletedSessions(): Flow<List<WorkoutSessionWithSets>> =
        workoutDao.observeCompletedSessions().map { list -> list.map { it.toDomain() } }

    fun observeSessionById(sessionId: Long): Flow<WorkoutSessionWithSets?> =
        workoutDao.observeSessionById(sessionId).map { it?.toDomain() }

    suspend fun getSessionById(sessionId: Long): WorkoutSessionWithSets? =
        workoutDao.getSessionById(sessionId)?.toDomain()

    suspend fun startEmptyWorkout(title: String = "Workout"): Long {
        return database.withTransaction {
            val active = workoutDao.getActiveSession()
            if (active != null) return@withTransaction active.session.id

            val nowWall = clock.wallTimeMs()
            val nowElapsed = clock.elapsedRealtimeMs()
            workoutDao.insertSession(
                WorkoutSessionEntity(
                    title = title.ifBlank { "Workout" },
                    routineId = null,
                    status = WorkoutSessionStatus.IN_PROGRESS,
                    startedAtEpochMs = nowWall,
                    endedAtEpochMs = null,
                    activeDurationSeconds = 0,
                    lastResumedElapsedMs = nowElapsed,
                    accumulatedBeforeResumeSeconds = 0,
                    notes = ""
                )
            )
        }
    }

    suspend fun startRoutineWorkout(routineId: Long): Long {
        return database.withTransaction {
            val active = workoutDao.getActiveSession()
            if (active != null) return@withTransaction active.session.id

            val routine = routineDao.getRoutineWithItems(routineId)?.routine
            val nowWall = clock.wallTimeMs()
            val nowElapsed = clock.elapsedRealtimeMs()
            workoutDao.insertSession(
                WorkoutSessionEntity(
                    title = routine?.name ?: "Workout",
                    routineId = routine?.id,
                    status = WorkoutSessionStatus.IN_PROGRESS,
                    startedAtEpochMs = nowWall,
                    endedAtEpochMs = null,
                    activeDurationSeconds = 0,
                    lastResumedElapsedMs = nowElapsed,
                    accumulatedBeforeResumeSeconds = 0,
                    notes = ""
                )
            )
        }
    }

    suspend fun pauseSession(sessionId: Long) {
        database.withTransaction {
            val session = workoutDao.getSessionEntityById(sessionId) ?: return@withTransaction
            if (session.status != WorkoutSessionStatus.IN_PROGRESS) return@withTransaction

            val totalSeconds = computeTotalElapsedSeconds(session, clock.elapsedRealtimeMs())
            workoutDao.updateSession(
                session.copy(
                    status = WorkoutSessionStatus.PAUSED,
                    activeDurationSeconds = totalSeconds,
                    accumulatedBeforeResumeSeconds = totalSeconds,
                    lastResumedElapsedMs = null
                )
            )
        }
    }

    suspend fun resumeSession(sessionId: Long) {
        database.withTransaction {
            val session = workoutDao.getSessionEntityById(sessionId) ?: return@withTransaction
            if (session.status != WorkoutSessionStatus.PAUSED) return@withTransaction

            workoutDao.updateSession(
                session.copy(
                    status = WorkoutSessionStatus.IN_PROGRESS,
                    lastResumedElapsedMs = clock.elapsedRealtimeMs()
                )
            )
        }
    }

    suspend fun logSet(
        sessionId: Long,
        exercise: Exercise,
        repsOrSeconds: Int
    ): Long {
        val safeValue = repsOrSeconds.coerceAtLeast(1)
        return database.withTransaction {
            val existingSets = workoutDao.getSetsForSession(sessionId)
            val nextOrder = (existingSets.maxOfOrNull { it.setOrder } ?: 0) + 1
            workoutDao.insertSet(
                WorkoutSetEntity(
                    sessionId = sessionId,
                    exerciseId = exercise.id,
                    exerciseNameSnapshot = exercise.name,
                    categorySnapshot = exercise.category,
                    trackingTypeSnapshot = exercise.trackingType,
                    setOrder = nextOrder,
                    repsOrSeconds = safeValue,
                    completedAtEpochMs = clock.wallTimeMs()
                )
            )
        }
    }

    suspend fun updateActiveSet(setId: Long, repsOrSeconds: Int) {
        val safeValue = repsOrSeconds.coerceAtLeast(1)
        database.withTransaction {
            val existingSession = workoutDao.getActiveSession() ?: return@withTransaction
            val target = existingSession.sets.firstOrNull { it.id == setId } ?: return@withTransaction
            workoutDao.updateSet(target.copy(repsOrSeconds = safeValue))
        }
    }

    suspend fun deleteActiveSet(setId: Long) {
        workoutDao.deleteSetById(setId)
    }

    suspend fun finishSession(sessionId: Long, notes: String): Boolean {
        return database.withTransaction {
            val relation = workoutDao.getSessionById(sessionId) ?: return@withTransaction false
            val session = relation.session
            if (session.status == WorkoutSessionStatus.COMPLETED ||
                session.status == WorkoutSessionStatus.CANCELLED
            ) {
                return@withTransaction false
            }

            val totalSeconds = computeTotalElapsedSeconds(session, clock.elapsedRealtimeMs())
            val nowWall = clock.wallTimeMs()
            workoutDao.updateSession(
                session.copy(
                    status = WorkoutSessionStatus.COMPLETED,
                    endedAtEpochMs = nowWall,
                    activeDurationSeconds = totalSeconds,
                    accumulatedBeforeResumeSeconds = totalSeconds,
                    lastResumedElapsedMs = null,
                    notes = notes.trim()
                )
            )

            val affectedExerciseIds = relation.sets.mapNotNull { it.exerciseId }.distinct()
            for (exerciseId in affectedExerciseIds) {
                recalculatePrForExercise(exerciseId, nowWall)
            }
            true
        }
    }

    suspend fun cancelSession(sessionId: Long) {
        database.withTransaction {
            val session = workoutDao.getSessionEntityById(sessionId) ?: return@withTransaction
            if (session.status == WorkoutSessionStatus.IN_PROGRESS ||
                session.status == WorkoutSessionStatus.PAUSED
            ) {
                workoutDao.deleteSessionById(sessionId)
            }
        }
    }

    suspend fun updatePastSession(
        sessionId: Long,
        title: String,
        startedAtEpochMs: Long,
        activeDurationSeconds: Int,
        notes: String,
        editedSets: List<EditableWorkoutSetInput>
    ) {
        database.withTransaction {
            val existing = workoutDao.getSessionById(sessionId) ?: return@withTransaction
            val previousExerciseIds = existing.sets.mapNotNull { it.exerciseId }.toSet()
            val safeDuration = activeDurationSeconds.coerceAtLeast(0)

            workoutDao.updateSession(
                existing.session.copy(
                    title = title.trim().ifBlank { existing.session.title },
                    startedAtEpochMs = startedAtEpochMs,
                    endedAtEpochMs = startedAtEpochMs + safeDuration * 1000L,
                    activeDurationSeconds = safeDuration,
                    accumulatedBeforeResumeSeconds = safeDuration,
                    lastResumedElapsedMs = null,
                    notes = notes.trim()
                )
            )

            workoutDao.deleteSetsForSession(sessionId)
            val replacementSets = editedSets.mapIndexed { index, item ->
                WorkoutSetEntity(
                    sessionId = sessionId,
                    exerciseId = item.exerciseId,
                    exerciseNameSnapshot = item.exerciseName,
                    categorySnapshot = item.category,
                    trackingTypeSnapshot = item.trackingType,
                    setOrder = index + 1,
                    repsOrSeconds = item.repsOrSeconds.coerceAtLeast(1),
                    completedAtEpochMs = item.completedAtEpochMs
                )
            }
            if (replacementSets.isNotEmpty()) {
                workoutDao.insertSets(replacementSets)
            }

            val allAffectedIds = previousExerciseIds + editedSets.mapNotNull { it.exerciseId }
            val nowWall = clock.wallTimeMs()
            for (exerciseId in allAffectedIds) {
                recalculatePrForExercise(exerciseId, nowWall)
            }
        }
    }

    suspend fun deleteCompletedSession(sessionId: Long) {
        database.withTransaction {
            val existing = workoutDao.getSessionById(sessionId) ?: return@withTransaction
            val affectedIds = existing.sets.mapNotNull { it.exerciseId }.distinct()
            workoutDao.deleteSessionById(sessionId)
            val nowWall = clock.wallTimeMs()
            for (exerciseId in affectedIds) {
                recalculatePrForExercise(exerciseId, nowWall)
            }
        }
    }

    private suspend fun recalculatePrForExercise(exerciseId: Long, nowWallMs: Long) {
        val exercise = exerciseDao.getById(exerciseId)
        if (exercise == null) {
            personalRecordDao.deleteForExercise(exerciseId)
            return
        }
        val completedSets = workoutDao.getCompletedSetsForExercise(exerciseId).map { it.toDomain() }
        val pr = PersonalRecordCalculator.calculateForExercise(
            exerciseId = exerciseId,
            trackingType = exercise.trackingType,
            completedSets = completedSets,
            nowEpochMs = nowWallMs
        )
        if (pr == null) {
            personalRecordDao.deleteForExercise(exerciseId)
        } else {
            personalRecordDao.upsert(
                PersonalRecordEntity(
                    exerciseId = pr.exerciseId,
                    bestSingleSetReps = pr.bestSingleSetReps,
                    bestTotalReps = pr.bestTotalReps,
                    longestDurationSeconds = pr.longestDurationSeconds,
                    bestSetSessionId = pr.bestSetSessionId,
                    bestTotalSessionId = pr.bestTotalSessionId,
                    longestDurationSessionId = pr.longestDurationSessionId,
                    updatedAtEpochMs = pr.updatedAtEpochMs
                )
            )
        }
    }

    private fun computeTotalElapsedSeconds(
        session: WorkoutSessionEntity,
        nowElapsedMs: Long
    ): Int {
        val resumedAt = session.lastResumedElapsedMs
        val deltaSeconds = if (session.status == WorkoutSessionStatus.IN_PROGRESS && resumedAt != null) {
            ((nowElapsedMs - resumedAt).coerceAtLeast(0L) / 1000L).toInt()
        } else {
            0
        }
        return (session.accumulatedBeforeResumeSeconds + deltaSeconds).coerceAtLeast(0)
    }
}

private fun WorkoutSessionWithSetsRelation.toDomain(): WorkoutSessionWithSets =
    WorkoutSessionWithSets(
        session = WorkoutSession(
            id = session.id,
            title = session.title,
            routineId = session.routineId,
            status = session.status,
            startedAtEpochMs = session.startedAtEpochMs,
            endedAtEpochMs = session.endedAtEpochMs,
            activeDurationSeconds = session.activeDurationSeconds,
            lastResumedElapsedMs = session.lastResumedElapsedMs,
            accumulatedBeforeResumeSeconds = session.accumulatedBeforeResumeSeconds,
            notes = session.notes
        ),
        sets = sets.sortedWith(compareBy({ it.setOrder }, { it.id })).map { it.toDomain() }
    )

internal fun WorkoutSetEntity.toDomain(): WorkoutSet = WorkoutSet(
    id = id,
    sessionId = sessionId,
    exerciseId = exerciseId,
    exerciseName = exerciseNameSnapshot,
    category = categorySnapshot,
    trackingType = trackingTypeSnapshot,
    setOrder = setOrder,
    repsOrSeconds = repsOrSeconds,
    completedAtEpochMs = completedAtEpochMs
)
