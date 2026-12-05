package com.arise.app.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.arise.app.domain.model.RestrictedAppCategory

@Entity(tableName = "restricted_apps")
data class RestrictedAppEntity(
    @PrimaryKey
    val packageName: String,
    val appLabel: String,
    val category: RestrictedAppCategory,
    val perAppDailyCapSeconds: Int?,
    val addedAtEpochMs: Long
)

@Entity(tableName = "study_whitelist_apps")
data class StudyWhitelistAppEntity(
    @PrimaryKey
    val packageName: String,
    val appLabel: String,
    val addedAtEpochMs: Long
)

@Entity(
    tableName = "app_usage_daily",
    indices = [
        Index(value = ["packageName", "localDate"], unique = true),
        Index(value = ["localDate"])
    ]
)
data class AppUsageDailyEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val packageName: String,
    val appLabel: String,
    val localDate: String,
    val foregroundSeconds: Int,
    val launchCount: Int,
    val lastUsedEpochMs: Long
)

@Entity(
    tableName = "manual_overrides",
    indices = [
        Index(value = ["localDate"]),
        Index(value = ["packageName", "localDate"])
    ]
)
data class ManualOverrideEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val packageName: String,
    val appLabel: String,
    val localDate: String,
    val durationSeconds: Int,
    val reason: String,
    val grantedAtEpochMs: Long,
    val expiresAtElapsedMs: Long
)
