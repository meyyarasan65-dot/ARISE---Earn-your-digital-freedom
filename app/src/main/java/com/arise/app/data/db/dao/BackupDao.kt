package com.arise.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.arise.app.data.db.entity.AppUsageDailyEntity
import com.arise.app.data.db.entity.CreditLedgerEntity
import com.arise.app.data.db.entity.DailyReflectionEntity
import com.arise.app.data.db.entity.ExerciseEntity
import com.arise.app.data.db.entity.FocusSessionEntity
import com.arise.app.data.db.entity.GoalEntity
import com.arise.app.data.db.entity.GoalMilestoneEntity
import com.arise.app.data.db.entity.ManualOverrideEntity
import com.arise.app.data.db.entity.NotificationSettingsEntity
import com.arise.app.data.db.entity.PersonalRecordEntity
import com.arise.app.data.db.entity.RestDayEntity
import com.arise.app.data.db.entity.RestrictedAppEntity
import com.arise.app.data.db.entity.RoutineEntity
import com.arise.app.data.db.entity.RoutineExerciseEntity
import com.arise.app.data.db.entity.SleepLogEntity
import com.arise.app.data.db.entity.SleepRoutineStepEntity
import com.arise.app.data.db.entity.StudyWhitelistAppEntity
import com.arise.app.data.db.entity.TaskEntity
import com.arise.app.data.db.entity.WalletSettingsEntity
import com.arise.app.data.db.entity.WorkoutSessionEntity
import com.arise.app.data.db.entity.WorkoutSetEntity

@Dao
interface BackupDao {
    @Query("SELECT * FROM exercises ORDER BY id ASC")
    suspend fun getAllExercises(): List<ExerciseEntity>

    @Query("SELECT * FROM routines ORDER BY id ASC")
    suspend fun getAllRoutines(): List<RoutineEntity>

    @Query("SELECT * FROM routine_exercises ORDER BY id ASC")
    suspend fun getAllRoutineExercises(): List<RoutineExerciseEntity>

    @Query("SELECT * FROM workout_sessions ORDER BY id ASC")
    suspend fun getAllWorkoutSessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sets ORDER BY id ASC")
    suspend fun getAllWorkoutSets(): List<WorkoutSetEntity>

    @Query("SELECT * FROM personal_records ORDER BY exerciseId ASC")
    suspend fun getAllPersonalRecords(): List<PersonalRecordEntity>

    @Query("SELECT * FROM credit_ledger ORDER BY id ASC")
    suspend fun getAllCreditLedger(): List<CreditLedgerEntity>

    @Query("SELECT * FROM wallet_settings ORDER BY id ASC")
    suspend fun getAllWalletSettings(): List<WalletSettingsEntity>

    @Query("SELECT * FROM restricted_apps ORDER BY packageName ASC")
    suspend fun getAllRestrictedApps(): List<RestrictedAppEntity>

    @Query("SELECT * FROM study_whitelist_apps ORDER BY packageName ASC")
    suspend fun getAllStudyWhitelistApps(): List<StudyWhitelistAppEntity>

    @Query("SELECT * FROM app_usage_daily ORDER BY id ASC")
    suspend fun getAllAppUsageDaily(): List<AppUsageDailyEntity>

    @Query("SELECT * FROM manual_overrides ORDER BY id ASC")
    suspend fun getAllManualOverrides(): List<ManualOverrideEntity>

    @Query("SELECT * FROM tasks ORDER BY id ASC")
    suspend fun getAllTasks(): List<TaskEntity>

    @Query("SELECT * FROM focus_sessions ORDER BY id ASC")
    suspend fun getAllFocusSessions(): List<FocusSessionEntity>

    @Query("SELECT * FROM rest_days ORDER BY localDate ASC")
    suspend fun getAllRestDays(): List<RestDayEntity>

    @Query("SELECT * FROM sleep_logs ORDER BY localDate ASC")
    suspend fun getAllSleepLogs(): List<SleepLogEntity>

    @Query("SELECT * FROM daily_reflections ORDER BY localDate ASC")
    suspend fun getAllDailyReflections(): List<DailyReflectionEntity>

    @Query("SELECT * FROM notification_settings ORDER BY id ASC")
    suspend fun getAllNotificationSettings(): List<NotificationSettingsEntity>

    @Query("SELECT * FROM goals ORDER BY id ASC")
    suspend fun getAllGoals(): List<GoalEntity>

    @Query("SELECT * FROM goal_milestones ORDER BY id ASC")
    suspend fun getAllGoalMilestones(): List<GoalMilestoneEntity>

    @Query("SELECT * FROM sleep_routine_steps ORDER BY id ASC")
    suspend fun getAllSleepRoutineSteps(): List<SleepRoutineStepEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(items: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutines(items: List<RoutineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineExercises(items: List<RoutineExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutSessions(items: List<WorkoutSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutSets(items: List<WorkoutSetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPersonalRecords(items: List<PersonalRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCreditLedger(items: List<CreditLedgerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWalletSettings(items: List<WalletSettingsEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRestrictedApps(items: List<RestrictedAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyWhitelistApps(items: List<StudyWhitelistAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppUsageDaily(items: List<AppUsageDailyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertManualOverrides(items: List<ManualOverrideEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(items: List<TaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSessions(items: List<FocusSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRestDays(items: List<RestDayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepLogs(items: List<SleepLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyReflections(items: List<DailyReflectionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotificationSettings(items: List<NotificationSettingsEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoals(items: List<GoalEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoalMilestones(items: List<GoalMilestoneEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepRoutineSteps(items: List<SleepRoutineStepEntity>)

    @Query("DELETE FROM personal_records")
    suspend fun clearPersonalRecords()

    @Query("DELETE FROM workout_sets")
    suspend fun clearWorkoutSets()

    @Query("DELETE FROM workout_sessions")
    suspend fun clearWorkoutSessions()

    @Query("DELETE FROM routine_exercises")
    suspend fun clearRoutineExercises()

    @Query("DELETE FROM routines")
    suspend fun clearRoutines()

    @Query("DELETE FROM focus_sessions")
    suspend fun clearFocusSessions()

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM exercises")
    suspend fun clearExercises()

    @Query("DELETE FROM credit_ledger")
    suspend fun clearCreditLedger()

    @Query("DELETE FROM wallet_settings")
    suspend fun clearWalletSettings()

    @Query("DELETE FROM restricted_apps")
    suspend fun clearRestrictedApps()

    @Query("DELETE FROM study_whitelist_apps")
    suspend fun clearStudyWhitelistApps()

    @Query("DELETE FROM app_usage_daily")
    suspend fun clearAppUsageDaily()

    @Query("DELETE FROM manual_overrides")
    suspend fun clearManualOverrides()

    @Query("DELETE FROM rest_days")
    suspend fun clearRestDays()

    @Query("DELETE FROM sleep_logs")
    suspend fun clearSleepLogs()

    @Query("DELETE FROM daily_reflections")
    suspend fun clearDailyReflections()

    @Query("DELETE FROM notification_settings")
    suspend fun clearNotificationSettings()

    @Query("DELETE FROM goal_milestones")
    suspend fun clearGoalMilestones()

    @Query("DELETE FROM goals")
    suspend fun clearGoals()

    @Query("DELETE FROM sleep_routine_steps")
    suspend fun clearSleepRoutineSteps()

    @Transaction
    suspend fun clearAllTablesInOrder() {
        clearPersonalRecords()
        clearWorkoutSets()
        clearWorkoutSessions()
        clearRoutineExercises()
        clearRoutines()
        clearFocusSessions()
        clearTasks()
        clearExercises()
        clearCreditLedger()
        clearWalletSettings()
        clearRestrictedApps()
        clearStudyWhitelistApps()
        clearAppUsageDaily()
        clearManualOverrides()
        clearRestDays()
        clearSleepLogs()
        clearDailyReflections()
        clearNotificationSettings()
        clearGoalMilestones()
        clearGoals()
        clearSleepRoutineSteps()
    }
}
