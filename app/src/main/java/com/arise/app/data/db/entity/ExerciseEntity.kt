package com.arise.app.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val category: ExerciseCategory,
    val trackingType: ExerciseTrackingType,
    val targetSets: Int,
    val targetRepsOrSeconds: Int,
    val restSeconds: Int,
    val creditSecondsPerUnit: Int,
    val notes: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
