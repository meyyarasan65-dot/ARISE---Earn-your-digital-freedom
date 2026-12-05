package com.arise.app.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.arise.app.data.db.entity.WorkoutSessionEntity
import com.arise.app.data.db.entity.WorkoutSetEntity
import com.arise.app.domain.model.WorkoutSessionStatus
import kotlinx.coroutines.flow.Flow

data class WorkoutSessionWithSetsRelation(
    @Embedded val session: WorkoutSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val sets: List<WorkoutSetEntity>
)

@Dao
interface WorkoutDao {
    @Transaction
    @Query(
        "SELECT * FROM workout_sessions " +
            "WHERE status IN ('IN_PROGRESS', 'PAUSED') " +
            "ORDER BY startedAtEpochMs DESC LIMIT 1"
    )
    fun observeActiveSession(): Flow<WorkoutSessionWithSetsRelation?>

    @Transaction
    @Query(
        "SELECT * FROM workout_sessions " +
            "WHERE status IN ('IN_PROGRESS', 'PAUSED') " +
            "ORDER BY startedAtEpochMs DESC LIMIT 1"
    )
    suspend fun getActiveSession(): WorkoutSessionWithSetsRelation?

    @Transaction
    @Query(
        "SELECT * FROM workout_sessions " +
            "WHERE status = 'COMPLETED' " +
            "ORDER BY startedAtEpochMs DESC"
    )
    fun observeCompletedSessions(): Flow<List<WorkoutSessionWithSetsRelation>>

    @Transaction
    @Query(
        "SELECT * FROM workout_sessions " +
            "WHERE status = 'COMPLETED' " +
            "ORDER BY startedAtEpochMs DESC"
    )
    suspend fun getCompletedSessions(): List<WorkoutSessionWithSetsRelation>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId")
    fun observeSessionById(sessionId: Long): Flow<WorkoutSessionWithSetsRelation?>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): WorkoutSessionWithSetsRelation?

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId")
    suspend fun getSessionEntityById(sessionId: Long): WorkoutSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(entity: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(entity: WorkoutSessionEntity)

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(entity: WorkoutSetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(entities: List<WorkoutSetEntity>)

    @Update
    suspend fun updateSet(entity: WorkoutSetEntity)

    @Query("DELETE FROM workout_sets WHERE id = :setId")
    suspend fun deleteSetById(setId: Long)

    @Query("DELETE FROM workout_sets WHERE sessionId = :sessionId")
    suspend fun deleteSetsForSession(sessionId: Long)

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY setOrder ASC, id ASC")
    suspend fun getSetsForSession(sessionId: Long): List<WorkoutSetEntity>

    @Query(
        "SELECT ws.* FROM workout_sets ws " +
            "INNER JOIN workout_sessions s ON ws.sessionId = s.id " +
            "WHERE s.status = 'COMPLETED' AND ws.exerciseId = :exerciseId"
    )
    suspend fun getCompletedSetsForExercise(exerciseId: Long): List<WorkoutSetEntity>

    @Query("UPDATE workout_sessions SET status = :status WHERE id = :sessionId")
    suspend fun updateStatus(sessionId: Long, status: WorkoutSessionStatus)
}
