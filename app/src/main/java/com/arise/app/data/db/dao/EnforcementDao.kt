package com.arise.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.arise.app.data.db.entity.AppUsageDailyEntity
import com.arise.app.data.db.entity.ManualOverrideEntity
import com.arise.app.data.db.entity.RestrictedAppEntity
import com.arise.app.data.db.entity.StudyWhitelistAppEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EnforcementDao {
    @Query("SELECT * FROM restricted_apps ORDER BY appLabel ASC")
    fun observeRestrictedApps(): Flow<List<RestrictedAppEntity>>

    @Query("SELECT * FROM restricted_apps ORDER BY appLabel ASC")
    suspend fun getRestrictedApps(): List<RestrictedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRestrictedApp(entity: RestrictedAppEntity)

    @Query("DELETE FROM restricted_apps WHERE packageName = :packageName")
    suspend fun deleteRestrictedApp(packageName: String)

    @Query("SELECT * FROM study_whitelist_apps ORDER BY appLabel ASC")
    fun observeStudyWhitelist(): Flow<List<StudyWhitelistAppEntity>>

    @Query("SELECT * FROM study_whitelist_apps ORDER BY appLabel ASC")
    suspend fun getStudyWhitelist(): List<StudyWhitelistAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyWhitelistApp(entity: StudyWhitelistAppEntity)

    @Query("DELETE FROM study_whitelist_apps WHERE packageName = :packageName")
    suspend fun deleteStudyWhitelistApp(packageName: String)

    @Query("SELECT * FROM app_usage_daily WHERE localDate >= :fromDate ORDER BY localDate DESC, foregroundSeconds DESC")
    fun observeUsageFromDate(fromDate: String): Flow<List<AppUsageDailyEntity>>

    @Query("SELECT * FROM app_usage_daily WHERE localDate = :localDate")
    suspend fun getUsageOnDate(localDate: String): List<AppUsageDailyEntity>

    @Query("SELECT * FROM app_usage_daily WHERE packageName = :packageName AND localDate = :localDate LIMIT 1")
    suspend fun getUsageForAppOnDate(packageName: String, localDate: String): AppUsageDailyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsageRow(entity: AppUsageDailyEntity): Long

    @Transaction
    suspend fun accumulateUsageDelta(
        packageName: String,
        appLabel: String,
        localDate: String,
        addedSeconds: Int,
        addedLaunches: Int,
        lastUsedEpochMs: Long
    ) {
        val existing = getUsageForAppOnDate(packageName, localDate)
        if (existing == null) {
            upsertUsageRow(
                AppUsageDailyEntity(
                    packageName = packageName,
                    appLabel = appLabel,
                    localDate = localDate,
                    foregroundSeconds = addedSeconds.coerceAtLeast(0),
                    launchCount = addedLaunches.coerceAtLeast(0),
                    lastUsedEpochMs = lastUsedEpochMs
                )
            )
        } else {
            upsertUsageRow(
                existing.copy(
                    appLabel = appLabel,
                    foregroundSeconds = existing.foregroundSeconds + addedSeconds.coerceAtLeast(0),
                    launchCount = existing.launchCount + addedLaunches.coerceAtLeast(0),
                    lastUsedEpochMs = maxOf(existing.lastUsedEpochMs, lastUsedEpochMs)
                )
            )
        }
    }

    @Query("SELECT * FROM manual_overrides WHERE localDate = :localDate ORDER BY grantedAtEpochMs DESC")
    fun observeOverridesOnDate(localDate: String): Flow<List<ManualOverrideEntity>>

    @Query("SELECT * FROM manual_overrides ORDER BY grantedAtEpochMs DESC LIMIT 50")
    fun observeRecentOverrides(): Flow<List<ManualOverrideEntity>>

    @Query("SELECT COUNT(*) FROM manual_overrides WHERE localDate = :localDate")
    suspend fun countOverridesOnDate(localDate: String): Int

    @Query("SELECT * FROM manual_overrides WHERE packageName = :packageName ORDER BY grantedAtEpochMs DESC LIMIT 1")
    suspend fun getLatestOverrideForApp(packageName: String): ManualOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOverride(entity: ManualOverrideEntity): Long
}
