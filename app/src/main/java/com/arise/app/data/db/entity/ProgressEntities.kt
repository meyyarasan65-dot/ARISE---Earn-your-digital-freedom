package com.arise.app.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sleep_logs")
data class SleepLogEntity(
    @PrimaryKey
    val localDate: String,
    val completed: Boolean,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "daily_reflections")
data class DailyReflectionEntity(
    @PrimaryKey
    val localDate: String,
    val content: String,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "notification_settings")
data class NotificationSettingsEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    val workoutReminderEnabled: Boolean = false,
    val workoutHour: Int = 8,
    val workoutMinute: Int = 0,
    val restTimerEndEnabled: Boolean = true,
    val focusCompleteEnabled: Boolean = true,
    val studyReminderEnabled: Boolean = false,
    val studyHour: Int = 18,
    val studyMinute: Int = 0,
    val allowanceWarningsEnabled: Boolean = true,
    val pendingPriorityDeadlineEnabled: Boolean = false,
    val priorityHour: Int = 19,
    val priorityMinute: Int = 0,
    val bedtimeReminderEnabled: Boolean = false,
    val bedtimeHour: Int = 22,
    val bedtimeMinute: Int = 30,
    val wakeUpReminderEnabled: Boolean = false,
    val wakeHour: Int = 6,
    val wakeMinute: Int = 30,
    val dailyReflectionEnabled: Boolean = false,
    val reflectionHour: Int = 21,
    val reflectionMinute: Int = 0
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
