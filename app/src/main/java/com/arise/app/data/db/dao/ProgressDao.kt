package com.arise.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.arise.app.data.db.entity.DailyReflectionEntity
import com.arise.app.data.db.entity.NotificationSettingsEntity
import com.arise.app.data.db.entity.SleepLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {
    @Query("SELECT * FROM sleep_logs WHERE localDate = :localDate LIMIT 1")
    fun observeSleepLog(localDate: String): Flow<SleepLogEntity?>

    @Query("SELECT * FROM sleep_logs ORDER BY localDate DESC")
    fun observeAllSleepLogs(): Flow<List<SleepLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSleepLog(entity: SleepLogEntity)

    @Query("SELECT * FROM daily_reflections WHERE localDate = :localDate LIMIT 1")
    fun observeReflection(localDate: String): Flow<DailyReflectionEntity?>

    @Query("SELECT * FROM daily_reflections ORDER BY localDate DESC")
    fun observeAllReflections(): Flow<List<DailyReflectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReflection(entity: DailyReflectionEntity)

    @Query("DELETE FROM daily_reflections WHERE localDate = :localDate")
    suspend fun deleteReflection(localDate: String)

    @Query("SELECT * FROM notification_settings WHERE id = 1")
    fun observeNotificationSettings(): Flow<NotificationSettingsEntity?>

    @Query("SELECT * FROM notification_settings WHERE id = 1")
    suspend fun getNotificationSettings(): NotificationSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotificationSettings(entity: NotificationSettingsEntity)
}
