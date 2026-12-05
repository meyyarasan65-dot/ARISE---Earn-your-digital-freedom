package com.arise.app.data.db

import androidx.room.TypeConverter
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.ExpirationMode
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.RestrictedAppCategory
import com.arise.app.domain.model.TaskPriority
import com.arise.app.domain.model.WorkoutSessionStatus

class AriseConverters {
    @TypeConverter
    fun fromCategory(value: ExerciseCategory): String = value.name

    @TypeConverter
    fun toCategory(raw: String): ExerciseCategory = ExerciseCategory.valueOf(raw)

    @TypeConverter
    fun fromTrackingType(value: ExerciseTrackingType): String = value.name

    @TypeConverter
    fun toTrackingType(raw: String): ExerciseTrackingType = ExerciseTrackingType.valueOf(raw)

    @TypeConverter
    fun fromSessionStatus(value: WorkoutSessionStatus): String = value.name

    @TypeConverter
    fun toSessionStatus(raw: String): WorkoutSessionStatus = WorkoutSessionStatus.valueOf(raw)

    @TypeConverter
    fun fromLedgerType(value: LedgerTransactionType): String = value.name

    @TypeConverter
    fun toLedgerType(raw: String): LedgerTransactionType = LedgerTransactionType.valueOf(raw)

    @TypeConverter
    fun fromExpirationMode(value: ExpirationMode): String = value.name

    @TypeConverter
    fun toExpirationMode(raw: String): ExpirationMode = ExpirationMode.valueOf(raw)

    @TypeConverter
    fun fromRestrictedAppCategory(value: RestrictedAppCategory): String = value.name

    @TypeConverter
    fun toRestrictedAppCategory(raw: String): RestrictedAppCategory =
        RestrictedAppCategory.valueOf(raw)

    @TypeConverter
    fun fromFocusSessionStatus(value: FocusSessionStatus): String = value.name

    @TypeConverter
    fun toFocusSessionStatus(raw: String): FocusSessionStatus =
        FocusSessionStatus.valueOf(raw)

    @TypeConverter
    fun fromTaskPriority(value: TaskPriority): String = value.name

    @TypeConverter
    fun toTaskPriority(raw: String): TaskPriority = TaskPriority.valueOf(raw)
}
