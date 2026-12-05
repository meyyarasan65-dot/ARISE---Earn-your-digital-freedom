package com.arise.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import com.arise.app.domain.backup.AriseBackupCodec
import com.arise.app.domain.backup.AriseBackupPayload
import com.arise.app.domain.backup.AriseBackupPreferences
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.ExpirationMode
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.RestrictedAppCategory
import com.arise.app.domain.model.TaskPriority
import com.arise.app.domain.model.WorkoutSessionStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRestoreRoundTripTest {

    private lateinit var database: AriseDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AriseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun backupRestorePreservesEveryTableLedgerAndExactBalance() = runBlocking {
        val backupDao = database.backupDao()
        val initialPayload = AriseBackupPayload(
            exportedAtEpochMs = 50_000L,
            expectedBalanceSeconds = 1140,
            preferences = AriseBackupPreferences(
                isDarkTheme = false,
                pollingIntervalSeconds = 4,
                isMonitoringEnabled = true,
                defaultRestSeconds = 75,
                autoStartRestAfterSet = false
            ),
            exercises = listOf(
                ExerciseEntity(
                    id = 10L,
                    name = "Pull-ups",
                    category = ExerciseCategory.BACK,
                    trackingType = ExerciseTrackingType.REPS,
                    targetSets = 4,
                    targetRepsOrSeconds = 10,
                    restSeconds = 90,
                    creditSecondsPerUnit = 30,
                    notes = "Full dead hang",
                    createdAtEpochMs = 1_000L,
                    updatedAtEpochMs = 2_000L
                )
            ),
            routines = listOf(
                RoutineEntity(
                    id = 20L,
                    name = "Pull Routine",
                    notes = "Back & core",
                    createdAtEpochMs = 1_500L,
                    updatedAtEpochMs = 2_500L
                )
            ),
            routineExercises = listOf(
                RoutineExerciseEntity(
                    id = 30L,
                    routineId = 20L,
                    exerciseId = 10L,
                    sortOrder = 0,
                    overrideTargetSets = 5,
                    overrideTargetRepsOrSeconds = 12,
                    overrideRestSeconds = 90
                )
            ),
            workoutSessions = listOf(
                WorkoutSessionEntity(
                    id = 40L,
                    title = "Pull Day",
                    routineId = 20L,
                    status = WorkoutSessionStatus.COMPLETED,
                    startedAtEpochMs = 5_000L,
                    endedAtEpochMs = 6_000L,
                    activeDurationSeconds = 1000,
                    lastResumedElapsedMs = null,
                    accumulatedBeforeResumeSeconds = 1000,
                    notes = "Clean reps"
                )
            ),
            workoutSets = listOf(
                WorkoutSetEntity(
                    id = 50L,
                    sessionId = 40L,
                    exerciseId = 10L,
                    exerciseNameSnapshot = "Pull-ups",
                    categorySnapshot = ExerciseCategory.BACK,
                    trackingTypeSnapshot = ExerciseTrackingType.REPS,
                    setOrder = 1,
                    repsOrSeconds = 12,
                    completedAtEpochMs = 5_400L
                )
            ),
            personalRecords = listOf(
                PersonalRecordEntity(
                    exerciseId = 10L,
                    bestSingleSetReps = 12,
                    bestTotalReps = 42,
                    longestDurationSeconds = 0,
                    bestSetSessionId = 40L,
                    bestTotalSessionId = 40L,
                    longestDurationSessionId = null,
                    updatedAtEpochMs = 6_000L
                )
            ),
            creditLedger = listOf(
                CreditLedgerEntity(
                    id = 1L,
                    referenceId = "workout:40",
                    type = LedgerTransactionType.EARN_WORKOUT,
                    amountSeconds = 1260,
                    balanceAfterSeconds = 1260,
                    activityLabel = "Pull Day",
                    appPackageName = null,
                    appLabel = null,
                    localDate = "2026-04-06",
                    createdAtEpochMs = 6_000L,
                    note = ""
                ),
                CreditLedgerEntity(
                    id = 2L,
                    referenceId = "focus:60",
                    type = LedgerTransactionType.EARN_FOCUS,
                    amountSeconds = 600,
                    balanceAfterSeconds = 1860,
                    activityLabel = "Study Sprint",
                    appPackageName = null,
                    appLabel = null,
                    localDate = "2026-04-06",
                    createdAtEpochMs = 16_000L,
                    note = ""
                ),
                CreditLedgerEntity(
                    id = 3L,
                    referenceId = "spend:2026-04-06:com.example.social:1",
                    type = LedgerTransactionType.SPEND_APP,
                    amountSeconds = -720,
                    balanceAfterSeconds = 1140,
                    activityLabel = "Social App",
                    appPackageName = "com.example.social",
                    appLabel = "Social App",
                    localDate = "2026-04-06",
                    createdAtEpochMs = 20_000L,
                    note = ""
                )
            ),
            walletSettings = listOf(
                WalletSettingsEntity(
                    id = 1,
                    dailyWorkoutCapSeconds = 3600,
                    dailyFocusCapSeconds = 3600,
                    dailyEntertainmentCapSeconds = 7200,
                    perAppDailyCapSeconds = 1800,
                    expirationMode = ExpirationMode.CAPPED_CARRY_OVER,
                    maxCarryOverSeconds = 1800,
                    dailyOverrideLimit = 2,
                    focusReward25MinSeconds = 300,
                    focusReward45MinSeconds = 600,
                    focusReward50MinSeconds = 720,
                    focusReward90MinSeconds = 1500,
                    focusCustomRewardPerMinuteSeconds = 12,
                    lastReconciledDate = "2026-04-06",
                    lastNinetyPercentAlertDate = null,
                    lastExhaustedAlertDate = null
                )
            ),
            restrictedApps = listOf(
                RestrictedAppEntity(
                    packageName = "com.example.social",
                    appLabel = "Social App",
                    category = RestrictedAppCategory.SOCIAL,
                    perAppDailyCapSeconds = 1200,
                    addedAtEpochMs = 2_000L
                )
            ),
            studyWhitelistApps = listOf(
                StudyWhitelistAppEntity(
                    packageName = "com.example.reader",
                    appLabel = "PDF Reader",
                    addedAtEpochMs = 2_100L
                )
            ),
            appUsageDaily = listOf(
                AppUsageDailyEntity(
                    id = 70L,
                    packageName = "com.example.social",
                    appLabel = "Social App",
                    localDate = "2026-04-06",
                    foregroundSeconds = 720,
                    launchCount = 3,
                    lastUsedEpochMs = 20_000L
                )
            ),
            manualOverrides = listOf(
                ManualOverrideEntity(
                    id = 80L,
                    packageName = "com.example.social",
                    appLabel = "Social App",
                    localDate = "2026-04-06",
                    durationSeconds = 300,
                    reason = "Urgent reply",
                    grantedAtEpochMs = 25_000L,
                    expiresAtElapsedMs = 325_000L
                )
            ),
            tasks = listOf(
                TaskEntity(
                    id = 90L,
                    title = "Revise OS notes",
                    notes = "Chapters 3-5",
                    category = "Study",
                    priority = TaskPriority.HIGH,
                    deadlineDate = "2026-04-07",
                    isCompleted = false,
                    completedAtEpochMs = null,
                    priorityForDate = "2026-04-06",
                    createdAtEpochMs = 3_000L,
                    updatedAtEpochMs = 4_000L
                )
            ),
            focusSessions = listOf(
                FocusSessionEntity(
                    id = 60L,
                    startedAtEpochMs = 10_000L,
                    endedAtEpochMs = 12_700L,
                    targetDurationSeconds = 2700,
                    actualDurationSeconds = 2700,
                    endElapsedRealtimeMs = null,
                    linkedTaskId = 90L,
                    linkedTaskTitleSnapshot = "Revise OS notes",
                    subjectTag = "OS",
                    isStudyMode = true,
                    studyBlockedPackagesCsv = "com.example.social",
                    status = FocusSessionStatus.COMPLETED,
                    localDate = "2026-04-06",
                    creditedSeconds = 600
                )
            ),
            restDays = listOf(
                RestDayEntity(
                    localDate = "2026-04-05",
                    note = "Scheduled rest",
                    createdAtEpochMs = 4_500L
                )
            ),
            sleepLogs = listOf(
                SleepLogEntity(
                    localDate = "2026-04-06",
                    completed = true,
                    updatedAtEpochMs = 26_000L
                )
            ),
            dailyReflections = listOf(
                DailyReflectionEntity(
                    localDate = "2026-04-06",
                    content = "Stayed off feeds after workout.",
                    updatedAtEpochMs = 27_000L
                )
            ),
            notificationSettings = listOf(
                NotificationSettingsEntity(
                    id = 1,
                    workoutReminderEnabled = true,
                    workoutHour = 7,
                    workoutMinute = 0,
                    restTimerEndEnabled = true,
                    focusCompleteEnabled = false,
                    studyReminderEnabled = true,
                    studyHour = 20,
                    studyMinute = 0,
                    allowanceWarningsEnabled = true,
                    pendingPriorityDeadlineEnabled = true,
                    priorityHour = 19,
                    priorityMinute = 30,
                    bedtimeReminderEnabled = false,
                    bedtimeHour = 23,
                    bedtimeMinute = 0,
                    wakeUpReminderEnabled = true,
                    wakeHour = 6,
                    wakeMinute = 30,
                    dailyReflectionEnabled = true,
                    reflectionHour = 21,
                    reflectionMinute = 0
                )
            ),
            goals = listOf(
                GoalEntity(
                    id = 100L,
                    title = "Run 5K under 24 min",
                    description = "Consistent conditioning",
                    category = "Training",
                    targetDate = "2026-05-15",
                    isCompleted = false,
                    completedAtEpochMs = null,
                    createdAtEpochMs = 1_000L,
                    updatedAtEpochMs = 2_000L
                )
            ),
            goalMilestones = listOf(
                GoalMilestoneEntity(
                    id = 101L,
                    goalId = 100L,
                    title = "3K steady pace",
                    sortOrder = 0,
                    isCompleted = true,
                    completedAtEpochMs = 1_500L
                )
            ),
            sleepRoutineSteps = listOf(
                SleepRoutineStepEntity(
                    id = 102L,
                    title = "Charge phone outside bedroom",
                    sortOrder = 0,
                    lastCompletedDate = "2026-04-06",
                    createdAtEpochMs = 1_000L
                )
            )
        )

        insertPayload(backupDao, initialPayload)
        assertEquals(1140, database.creditLedgerDao().getBalanceSeconds())

        val json = AriseBackupCodec.encode(
            initialPayload.copy(
                expectedBalanceSeconds = database.creditLedgerDao().getBalanceSeconds(),
                exercises = backupDao.getAllExercises(),
                routines = backupDao.getAllRoutines(),
                routineExercises = backupDao.getAllRoutineExercises(),
                workoutSessions = backupDao.getAllWorkoutSessions(),
                workoutSets = backupDao.getAllWorkoutSets(),
                personalRecords = backupDao.getAllPersonalRecords(),
                creditLedger = backupDao.getAllCreditLedger(),
                walletSettings = backupDao.getAllWalletSettings(),
                restrictedApps = backupDao.getAllRestrictedApps(),
                studyWhitelistApps = backupDao.getAllStudyWhitelistApps(),
                appUsageDaily = backupDao.getAllAppUsageDaily(),
                manualOverrides = backupDao.getAllManualOverrides(),
                tasks = backupDao.getAllTasks(),
                focusSessions = backupDao.getAllFocusSessions(),
                restDays = backupDao.getAllRestDays(),
                sleepLogs = backupDao.getAllSleepLogs(),
                dailyReflections = backupDao.getAllDailyReflections(),
                notificationSettings = backupDao.getAllNotificationSettings(),
                goals = backupDao.getAllGoals(),
                goalMilestones = backupDao.getAllGoalMilestones(),
                sleepRoutineSteps = backupDao.getAllSleepRoutineSteps()
            )
        )

        database.withTransaction {
            backupDao.clearAllTablesInOrder()
        }
        assertEquals(0, database.creditLedgerDao().getBalanceSeconds())
        assertEquals(0, backupDao.getAllExercises().size)

        val decoded = AriseBackupCodec.decode(json)
        database.withTransaction {
            backupDao.clearAllTablesInOrder()
            insertPayload(backupDao, decoded)
        }

        assertEquals(1140, database.creditLedgerDao().getBalanceSeconds())
        assertEquals(initialPayload.exercises, backupDao.getAllExercises())
        assertEquals(initialPayload.routines, backupDao.getAllRoutines())
        assertEquals(initialPayload.routineExercises, backupDao.getAllRoutineExercises())
        assertEquals(initialPayload.workoutSessions, backupDao.getAllWorkoutSessions())
        assertEquals(initialPayload.workoutSets, backupDao.getAllWorkoutSets())
        assertEquals(initialPayload.personalRecords, backupDao.getAllPersonalRecords())
        assertEquals(initialPayload.creditLedger, backupDao.getAllCreditLedger())
        assertEquals(initialPayload.walletSettings, backupDao.getAllWalletSettings())
        assertEquals(initialPayload.restrictedApps, backupDao.getAllRestrictedApps())
        assertEquals(initialPayload.studyWhitelistApps, backupDao.getAllStudyWhitelistApps())
        assertEquals(initialPayload.appUsageDaily, backupDao.getAllAppUsageDaily())
        assertEquals(initialPayload.manualOverrides, backupDao.getAllManualOverrides())
        assertEquals(initialPayload.tasks, backupDao.getAllTasks())
        assertEquals(initialPayload.focusSessions, backupDao.getAllFocusSessions())
        assertEquals(initialPayload.restDays, backupDao.getAllRestDays())
        assertEquals(initialPayload.sleepLogs, backupDao.getAllSleepLogs())
        assertEquals(initialPayload.dailyReflections, backupDao.getAllDailyReflections())
        assertEquals(initialPayload.notificationSettings, backupDao.getAllNotificationSettings())
        assertEquals(initialPayload.goals, backupDao.getAllGoals())
        assertEquals(initialPayload.goalMilestones, backupDao.getAllGoalMilestones())
        assertEquals(initialPayload.sleepRoutineSteps, backupDao.getAllSleepRoutineSteps())
    }

    private suspend fun insertPayload(backupDao: com.arise.app.data.db.dao.BackupDao, payload: AriseBackupPayload) {
        backupDao.insertExercises(payload.exercises)
        backupDao.insertRoutines(payload.routines)
        backupDao.insertRoutineExercises(payload.routineExercises)
        backupDao.insertWorkoutSessions(payload.workoutSessions)
        backupDao.insertWorkoutSets(payload.workoutSets)
        backupDao.insertPersonalRecords(payload.personalRecords)
        backupDao.insertCreditLedger(payload.creditLedger)
        backupDao.insertWalletSettings(payload.walletSettings)
        backupDao.insertRestrictedApps(payload.restrictedApps)
        backupDao.insertStudyWhitelistApps(payload.studyWhitelistApps)
        backupDao.insertAppUsageDaily(payload.appUsageDaily)
        backupDao.insertManualOverrides(payload.manualOverrides)
        backupDao.insertTasks(payload.tasks)
        backupDao.insertFocusSessions(payload.focusSessions)
        backupDao.insertRestDays(payload.restDays)
        backupDao.insertSleepLogs(payload.sleepLogs)
        backupDao.insertDailyReflections(payload.dailyReflections)
        backupDao.insertNotificationSettings(payload.notificationSettings)
        backupDao.insertGoals(payload.goals)
        backupDao.insertGoalMilestones(payload.goalMilestones)
        backupDao.insertSleepRoutineSteps(payload.sleepRoutineSteps)
    }
}
