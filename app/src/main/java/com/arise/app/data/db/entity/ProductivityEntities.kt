package com.arise.app.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.TaskPriority

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["isCompleted"]),
        Index(value = ["priorityForDate"])
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val notes: String,
    val category: String,
    val priority: TaskPriority,
    val deadlineDate: String?,
    val isCompleted: Boolean,
    val completedAtEpochMs: Long?,
    val priorityForDate: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedTaskId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["status"]),
        Index(value = ["localDate"]),
        Index(value = ["linkedTaskId"])
    ]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long?,
    val targetDurationSeconds: Int,
    val actualDurationSeconds: Int,
    val endElapsedRealtimeMs: Long?,
    val linkedTaskId: Long?,
    val linkedTaskTitleSnapshot: String?,
    val subjectTag: String,
    val isStudyMode: Boolean,
    val studyBlockedPackagesCsv: String,
    val status: FocusSessionStatus,
    val localDate: String,
    val creditedSeconds: Int
)

@Entity(tableName = "rest_days")
data class RestDayEntity(
    @PrimaryKey
    val localDate: String,
    val note: String,
    val createdAtEpochMs: Long
)
