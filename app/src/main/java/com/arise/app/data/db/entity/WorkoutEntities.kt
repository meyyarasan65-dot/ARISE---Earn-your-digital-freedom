package com.arise.app.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.WorkoutSessionStatus

@Entity(
    tableName = "workout_sessions",
    indices = [
        Index(value = ["status"]),
        Index(value = ["startedAtEpochMs"])
    ]
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val routineId: Long?,
    val status: WorkoutSessionStatus,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long?,
    val activeDurationSeconds: Int,
    val lastResumedElapsedMs: Long?,
    val accumulatedBeforeResumeSeconds: Int,
    val notes: String
)

@Entity(
    tableName = "workout_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["exerciseId"])
    ]
)
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sessionId: Long,
    val exerciseId: Long?,
    val exerciseNameSnapshot: String,
    val categorySnapshot: ExerciseCategory,
    val trackingTypeSnapshot: ExerciseTrackingType,
    val setOrder: Int,
    val repsOrSeconds: Int,
    val completedAtEpochMs: Long
)

@Entity(
    tableName = "personal_records",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PersonalRecordEntity(
    @PrimaryKey
    val exerciseId: Long,
    val bestSingleSetReps: Int,
    val bestTotalReps: Int,
    val longestDurationSeconds: Int,
    val bestSetSessionId: Long?,
    val bestTotalSessionId: Long?,
    val longestDurationSessionId: Long?,
    val updatedAtEpochMs: Long
)
