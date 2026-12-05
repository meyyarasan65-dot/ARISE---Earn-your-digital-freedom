package com.arise.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.arise.app.data.db.entity.FocusSessionEntity
import com.arise.app.data.db.entity.RestDayEntity
import com.arise.app.data.db.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductivityDao {
    @Query("SELECT * FROM focus_sessions WHERE status = 'RUNNING' ORDER BY startedAtEpochMs DESC LIMIT 1")
    fun observeRunningFocusSession(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_sessions WHERE status = 'RUNNING' ORDER BY startedAtEpochMs DESC LIMIT 1")
    suspend fun getRunningFocusSession(): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions WHERE id = :sessionId")
    suspend fun getFocusSessionById(sessionId: Long): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions ORDER BY startedAtEpochMs DESC")
    fun observeAllFocusSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE status = 'COMPLETED' ORDER BY startedAtEpochMs DESC")
    fun observeCompletedFocusSessions(): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(entity: FocusSessionEntity): Long

    @Update
    suspend fun updateFocusSession(entity: FocusSessionEntity)

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, priority ASC, createdAtEpochMs DESC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks WHERE priorityForDate = :localDate")
    suspend fun countPrioritiesForDate(localDate: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(entity: TaskEntity): Long

    @Update
    suspend fun updateTask(entity: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    @Query("SELECT * FROM rest_days WHERE localDate = :localDate LIMIT 1")
    fun observeRestDay(localDate: String): Flow<RestDayEntity?>

    @Query("SELECT * FROM rest_days ORDER BY localDate DESC")
    fun observeAllRestDays(): Flow<List<RestDayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRestDay(entity: RestDayEntity)

    @Query("DELETE FROM rest_days WHERE localDate = :localDate")
    suspend fun deleteRestDay(localDate: String)
}
