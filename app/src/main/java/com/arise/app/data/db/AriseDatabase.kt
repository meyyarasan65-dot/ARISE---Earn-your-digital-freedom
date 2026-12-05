package com.arise.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.arise.app.data.db.dao.BackupDao
import com.arise.app.data.db.dao.CreditLedgerDao
import com.arise.app.data.db.dao.EnforcementDao
import com.arise.app.data.db.dao.ExerciseDao
import com.arise.app.data.db.dao.PersonalRecordDao
import com.arise.app.data.db.dao.Phase7Dao
import com.arise.app.data.db.dao.ProductivityDao
import com.arise.app.data.db.dao.ProgressDao
import com.arise.app.data.db.dao.RoutineDao
import com.arise.app.data.db.dao.WalletSettingsDao
import com.arise.app.data.db.dao.WorkoutDao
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

@Database(
    entities = [
        ExerciseEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetEntity::class,
        PersonalRecordEntity::class,
        CreditLedgerEntity::class,
        WalletSettingsEntity::class,
        RestrictedAppEntity::class,
        StudyWhitelistAppEntity::class,
        AppUsageDailyEntity::class,
        ManualOverrideEntity::class,
        TaskEntity::class,
        FocusSessionEntity::class,
        RestDayEntity::class,
        SleepLogEntity::class,
        DailyReflectionEntity::class,
        NotificationSettingsEntity::class,
        GoalEntity::class,
        GoalMilestoneEntity::class,
        SleepRoutineStepEntity::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(AriseConverters::class)
abstract class AriseDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun personalRecordDao(): PersonalRecordDao
    abstract fun creditLedgerDao(): CreditLedgerDao
    abstract fun walletSettingsDao(): WalletSettingsDao
    abstract fun enforcementDao(): EnforcementDao
    abstract fun productivityDao(): ProductivityDao
    abstract fun progressDao(): ProgressDao
    abstract fun backupDao(): BackupDao
    abstract fun phase7Dao(): Phase7Dao

    companion object {
        const val DATABASE_NAME = "arise.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE exercises ADD COLUMN creditSecondsPerUnit INTEGER NOT NULL DEFAULT 15"
                )
                db.execSQL("UPDATE exercises SET creditSecondsPerUnit = 30 WHERE name = 'Push-ups'")
                db.execSQL("UPDATE exercises SET creditSecondsPerUnit = 20 WHERE name = 'Bodyweight squats'")
                db.execSQL("UPDATE exercises SET creditSecondsPerUnit = 2 WHERE name = 'Plank'")
                db.execSQL("UPDATE exercises SET creditSecondsPerUnit = 45 WHERE name = 'Pull-ups'")
                db.execSQL("UPDATE exercises SET creditSecondsPerUnit = 30 WHERE name = 'Pike push-ups'")
                db.execSQL("UPDATE exercises SET creditSecondsPerUnit = 35 WHERE name = 'Diamond push-ups'")
                db.execSQL("UPDATE exercises SET creditSecondsPerUnit = 35 WHERE name = 'Burpees'")
                db.execSQL("UPDATE exercises SET creditSecondsPerUnit = 2 WHERE name = 'Jumping jacks'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `credit_ledger` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `referenceId` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `amountSeconds` INTEGER NOT NULL,
                        `balanceAfterSeconds` INTEGER NOT NULL,
                        `activityLabel` TEXT NOT NULL,
                        `appPackageName` TEXT,
                        `appLabel` TEXT,
                        `localDate` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `note` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_credit_ledger_referenceId` ON `credit_ledger` (`referenceId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_credit_ledger_localDate` ON `credit_ledger` (`localDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_credit_ledger_createdAtEpochMs` ON `credit_ledger` (`createdAtEpochMs`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wallet_settings` (
                        `id` INTEGER NOT NULL,
                        `dailyWorkoutCapSeconds` INTEGER NOT NULL,
                        `dailyFocusCapSeconds` INTEGER NOT NULL,
                        `dailyEntertainmentCapSeconds` INTEGER NOT NULL,
                        `perAppDailyCapSeconds` INTEGER NOT NULL,
                        `expirationMode` TEXT NOT NULL,
                        `maxCarryOverSeconds` INTEGER NOT NULL,
                        `lastReconciledDate` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE wallet_settings ADD COLUMN dailyOverrideLimit INTEGER NOT NULL DEFAULT 2"
                )
                db.execSQL(
                    "ALTER TABLE wallet_settings ADD COLUMN lastNinetyPercentAlertDate TEXT"
                )
                db.execSQL(
                    "ALTER TABLE wallet_settings ADD COLUMN lastExhaustedAlertDate TEXT"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `restricted_apps` (
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `perAppDailyCapSeconds` INTEGER,
                        `addedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`packageName`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_whitelist_apps` (
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `addedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`packageName`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_usage_daily` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `foregroundSeconds` INTEGER NOT NULL,
                        `launchCount` INTEGER NOT NULL,
                        `lastUsedEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_app_usage_daily_packageName_localDate` ON `app_usage_daily` (`packageName`, `localDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_app_usage_daily_localDate` ON `app_usage_daily` (`localDate`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `manual_overrides` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `grantedAtEpochMs` INTEGER NOT NULL,
                        `expiresAtElapsedMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_manual_overrides_localDate` ON `manual_overrides` (`localDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_manual_overrides_packageName_localDate` ON `manual_overrides` (`packageName`, `localDate`)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE wallet_settings ADD COLUMN focusReward25MinSeconds INTEGER NOT NULL DEFAULT 300"
                )
                db.execSQL(
                    "ALTER TABLE wallet_settings ADD COLUMN focusReward45MinSeconds INTEGER NOT NULL DEFAULT 600"
                )
                db.execSQL(
                    "ALTER TABLE wallet_settings ADD COLUMN focusReward50MinSeconds INTEGER NOT NULL DEFAULT 720"
                )
                db.execSQL(
                    "ALTER TABLE wallet_settings ADD COLUMN focusReward90MinSeconds INTEGER NOT NULL DEFAULT 1500"
                )
                db.execSQL(
                    "ALTER TABLE wallet_settings ADD COLUMN focusCustomRewardPerMinuteSeconds INTEGER NOT NULL DEFAULT 12"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `deadlineDate` TEXT,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAtEpochMs` INTEGER,
                        `priorityForDate` TEXT,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_isCompleted` ON `tasks` (`isCompleted`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_priorityForDate` ON `tasks` (`priorityForDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `startedAtEpochMs` INTEGER NOT NULL,
                        `endedAtEpochMs` INTEGER,
                        `targetDurationSeconds` INTEGER NOT NULL,
                        `actualDurationSeconds` INTEGER NOT NULL,
                        `endElapsedRealtimeMs` INTEGER,
                        `linkedTaskId` INTEGER,
                        `linkedTaskTitleSnapshot` TEXT,
                        `subjectTag` TEXT NOT NULL,
                        `isStudyMode` INTEGER NOT NULL,
                        `studyBlockedPackagesCsv` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `creditedSeconds` INTEGER NOT NULL,
                        FOREIGN KEY(`linkedTaskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_status` ON `focus_sessions` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_localDate` ON `focus_sessions` (`localDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_linkedTaskId` ON `focus_sessions` (`linkedTaskId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rest_days` (
                        `localDate` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`localDate`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sleep_logs` (
                        `localDate` TEXT NOT NULL,
                        `completed` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`localDate`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_reflections` (
                        `localDate` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`localDate`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notification_settings` (
                        `id` INTEGER NOT NULL,
                        `workoutReminderEnabled` INTEGER NOT NULL,
                        `workoutHour` INTEGER NOT NULL,
                        `workoutMinute` INTEGER NOT NULL,
                        `restTimerEndEnabled` INTEGER NOT NULL,
                        `focusCompleteEnabled` INTEGER NOT NULL,
                        `studyReminderEnabled` INTEGER NOT NULL,
                        `studyHour` INTEGER NOT NULL,
                        `studyMinute` INTEGER NOT NULL,
                        `allowanceWarningsEnabled` INTEGER NOT NULL,
                        `pendingPriorityDeadlineEnabled` INTEGER NOT NULL,
                        `priorityHour` INTEGER NOT NULL,
                        `priorityMinute` INTEGER NOT NULL,
                        `bedtimeReminderEnabled` INTEGER NOT NULL,
                        `bedtimeHour` INTEGER NOT NULL,
                        `bedtimeMinute` INTEGER NOT NULL,
                        `wakeUpReminderEnabled` INTEGER NOT NULL,
                        `wakeHour` INTEGER NOT NULL,
                        `wakeMinute` INTEGER NOT NULL,
                        `dailyReflectionEnabled` INTEGER NOT NULL,
                        `reflectionHour` INTEGER NOT NULL,
                        `reflectionMinute` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `targetDate` TEXT,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAtEpochMs` INTEGER,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goal_milestones` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `goalId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAtEpochMs` INTEGER,
                        FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_milestones_goalId` ON `goal_milestones` (`goalId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sleep_routine_steps` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `lastCompletedDate` TEXT,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
