package com.arise.app.domain.backup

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
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.ExpirationMode
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.RestrictedAppCategory
import com.arise.app.domain.model.TaskPriority
import com.arise.app.domain.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class AriseBackupCodecTest {

    @Test
    fun defaultBackupFileNameFormatsDateAsBasicIso() {
        val fileName = AriseBackupCodec.defaultBackupFileName(LocalDate.of(2026, 4, 7))
        assertEquals("arise_backup_20260407.json", fileName)
    }

    @Test
    fun encodeAndDecodeRoundTripPreservesAllTablesPreferencesAndLedgerBalance() {
        val ledger = listOf(
            CreditLedgerEntity(
                id = 1L,
                referenceId = "workout:1",
                type = LedgerTransactionType.EARN_WORKOUT,
                amountSeconds = 1200,
                balanceAfterSeconds = 1200,
                activityLabel = "Push-ups",
                appPackageName = null,
                appLabel = null,
                localDate = "2026-04-06",
                createdAtEpochMs = 10_000L,
                note = "Upper body \"day\"\nline2"
            ),
            CreditLedgerEntity(
                id = 2L,
                referenceId = "focus:1",
                type = LedgerTransactionType.EARN_FOCUS,
                amountSeconds = 600,
                balanceAfterSeconds = 1800,
                activityLabel = "Deep study",
                appPackageName = null,
                appLabel = null,
                localDate = "2026-04-06",
                createdAtEpochMs = 20_000L,
                note = ""
            ),
            CreditLedgerEntity(
                id = 3L,
                referenceId = "spend:2026-04-06:com.example.video:1",
                type = LedgerTransactionType.SPEND_APP,
                amountSeconds = -420,
                balanceAfterSeconds = 1380,
                activityLabel = "Video App",
                appPackageName = "com.example.video",
                appLabel = "Video App",
                localDate = "2026-04-06",
                createdAtEpochMs = 30_000L,
                note = "Watched clip"
            )
        )

        val payload = AriseBackupPayload(
            exportedAtEpochMs = 99_999L,
            expectedBalanceSeconds = 1380,
            preferences = AriseBackupPreferences(
                isDarkTheme = false,
                pollingIntervalSeconds = 4,
                isMonitoringEnabled = true,
                defaultRestSeconds = 90,
                autoStartRestAfterSet = false
            ),
            exercises = listOf(
                ExerciseEntity(
                    id = 1L,
                    name = "Push-ups",
                    category = ExerciseCategory.CHEST,
                    trackingType = ExerciseTrackingType.REPS,
                    targetSets = 4,
                    targetRepsOrSeconds = 20,
                    restSeconds = 75,
                    creditSecondsPerUnit = 15,
                    notes = "Chest to deck",
                    createdAtEpochMs = 1_000L,
                    updatedAtEpochMs = 2_000L
                )
            ),
            routines = listOf(
                RoutineEntity(
                    id = 1L,
                    name = "Push Day",
                    notes = "Morning routine",
                    createdAtEpochMs = 1_100L,
                    updatedAtEpochMs = 2_100L
                )
            ),
            routineExercises = listOf(
                RoutineExerciseEntity(
                    id = 1L,
                    routineId = 1L,
                    exerciseId = 1L,
                    sortOrder = 0,
                    overrideTargetSets = 5,
                    overrideTargetRepsOrSeconds = null,
                    overrideRestSeconds = 90
                )
            ),
            workoutSessions = listOf(
                WorkoutSessionEntity(
                    id = 1L,
                    title = "Morning Push",
                    routineId = 1L,
                    status = WorkoutSessionStatus.COMPLETED,
                    startedAtEpochMs = 5_000L,
                    endedAtEpochMs = 6_200L,
                    activeDurationSeconds = 1200,
                    lastResumedElapsedMs = null,
                    accumulatedBeforeResumeSeconds = 1200,
                    notes = "Felt strong"
                )
            ),
            workoutSets = listOf(
                WorkoutSetEntity(
                    id = 1L,
                    sessionId = 1L,
                    exerciseId = 1L,
                    exerciseNameSnapshot = "Push-ups",
                    categorySnapshot = ExerciseCategory.CHEST,
                    trackingTypeSnapshot = ExerciseTrackingType.REPS,
                    setOrder = 1,
                    repsOrSeconds = 25,
                    completedAtEpochMs = 5_500L
                )
            ),
            personalRecords = listOf(
                PersonalRecordEntity(
                    exerciseId = 1L,
                    bestSingleSetReps = 25,
                    bestTotalReps = 80,
                    longestDurationSeconds = 0,
                    bestSetSessionId = 1L,
                    bestTotalSessionId = 1L,
                    longestDurationSessionId = null,
                    updatedAtEpochMs = 6_200L
                )
            ),
            creditLedger = ledger,
            walletSettings = listOf(
                WalletSettingsEntity(
                    id = 1,
                    dailyWorkoutCapSeconds = 3600,
                    dailyFocusCapSeconds = 2400,
                    dailyEntertainmentCapSeconds = 5400,
                    perAppDailyCapSeconds = 1800,
                    expirationMode = ExpirationMode.MIDNIGHT_RESET,
                    maxCarryOverSeconds = 1800,
                    dailyOverrideLimit = 3,
                    focusReward25MinSeconds = 360,
                    focusReward45MinSeconds = 720,
                    focusReward50MinSeconds = 840,
                    focusReward90MinSeconds = 1800,
                    focusCustomRewardPerMinuteSeconds = 15,
                    lastReconciledDate = "2026-04-06",
                    lastNinetyPercentAlertDate = null,
                    lastExhaustedAlertDate = "2026-04-05"
                )
            ),
            restrictedApps = listOf(
                RestrictedAppEntity(
                    packageName = "com.example.video",
                    appLabel = "Video App",
                    category = RestrictedAppCategory.ENTERTAINMENT,
                    perAppDailyCapSeconds = 1500,
                    addedAtEpochMs = 3_000L
                )
            ),
            studyWhitelistApps = listOf(
                StudyWhitelistAppEntity(
                    packageName = "com.example.notes",
                    appLabel = "Notes",
                    addedAtEpochMs = 3_500L
                )
            ),
            appUsageDaily = listOf(
                AppUsageDailyEntity(
                    id = 1L,
                    packageName = "com.example.video",
                    appLabel = "Video App",
                    localDate = "2026-04-06",
                    foregroundSeconds = 420,
                    launchCount = 2,
                    lastUsedEpochMs = 30_000L
                )
            ),
            manualOverrides = listOf(
                ManualOverrideEntity(
                    id = 1L,
                    packageName = "com.example.video",
                    appLabel = "Video App",
                    localDate = "2026-04-06",
                    durationSeconds = 300,
                    reason = "Check message",
                    grantedAtEpochMs = 40_000L,
                    expiresAtElapsedMs = 340_000L
                )
            ),
            tasks = listOf(
                TaskEntity(
                    id = 1L,
                    title = "Finish DBMS assignment",
                    notes = "Q1-Q4",
                    category = "Study",
                    priority = TaskPriority.HIGH,
                    deadlineDate = "2026-04-08",
                    isCompleted = false,
                    completedAtEpochMs = null,
                    priorityForDate = "2026-04-06",
                    createdAtEpochMs = 7_000L,
                    updatedAtEpochMs = 8_000L
                )
            ),
            focusSessions = listOf(
                FocusSessionEntity(
                    id = 1L,
                    startedAtEpochMs = 12_000L,
                    endedAtEpochMs = 14_700L,
                    targetDurationSeconds = 2700,
                    actualDurationSeconds = 2700,
                    endElapsedRealtimeMs = null,
                    linkedTaskId = 1L,
                    linkedTaskTitleSnapshot = "Finish DBMS assignment",
                    subjectTag = "DBMS",
                    isStudyMode = true,
                    studyBlockedPackagesCsv = "com.example.video",
                    status = FocusSessionStatus.COMPLETED,
                    localDate = "2026-04-06",
                    creditedSeconds = 600
                )
            ),
            restDays = listOf(
                RestDayEntity(
                    localDate = "2026-04-05",
                    note = "Recovery walk",
                    createdAtEpochMs = 9_000L
                )
            ),
            sleepLogs = listOf(
                SleepLogEntity(
                    localDate = "2026-04-06",
                    completed = true,
                    updatedAtEpochMs = 15_000L
                )
            ),
            dailyReflections = listOf(
                DailyReflectionEntity(
                    localDate = "2026-04-06",
                    content = "Consistent energy all day.",
                    updatedAtEpochMs = 50_000L
                )
            ),
            notificationSettings = listOf(
                NotificationSettingsEntity(
                    id = 1,
                    workoutReminderEnabled = false,
                    workoutHour = 6,
                    workoutMinute = 30,
                    restTimerEndEnabled = true,
                    focusCompleteEnabled = true,
                    studyReminderEnabled = false,
                    studyHour = 19,
                    studyMinute = 15,
                    allowanceWarningsEnabled = true,
                    pendingPriorityDeadlineEnabled = false,
                    priorityHour = 18,
                    priorityMinute = 45,
                    bedtimeReminderEnabled = true,
                    bedtimeHour = 22,
                    bedtimeMinute = 30,
                    wakeUpReminderEnabled = true,
                    wakeHour = 6,
                    wakeMinute = 15,
                    dailyReflectionEnabled = true,
                    reflectionHour = 21,
                    reflectionMinute = 30
                )
            ),
            goals = listOf(
                GoalEntity(
                    id = 1L,
                    title = "Complete DSA Sheet",
                    description = "All core topics",
                    category = "Study",
                    targetDate = "2026-06-01",
                    isCompleted = false,
                    completedAtEpochMs = null,
                    createdAtEpochMs = 5_000L,
                    updatedAtEpochMs = 6_000L
                )
            ),
            goalMilestones = listOf(
                GoalMilestoneEntity(
                    id = 1L,
                    goalId = 1L,
                    title = "Trees & Graphs",
                    sortOrder = 0,
                    isCompleted = true,
                    completedAtEpochMs = 5_500L
                )
            ),
            sleepRoutineSteps = listOf(
                SleepRoutineStepEntity(
                    id = 1L,
                    title = "Phone away before 10pm",
                    sortOrder = 0,
                    lastCompletedDate = "2026-04-06",
                    createdAtEpochMs = 4_000L
                )
            )
        )

        val json = AriseBackupCodec.encode(payload)
        val decoded = AriseBackupCodec.decode(json)

        assertEquals(payload, decoded)
        assertEquals(1380, decoded.creditLedger.sumOf { it.amountSeconds })
    }

    @Test
    fun decodeRejectsNonArisePayload() {
        val raw = """{"app":"OTHER","formatVersion":1}"""
        assertThrows(IllegalArgumentException::class.java) {
            AriseBackupCodec.decode(raw)
        }
    }

    @Test
    fun decodeRejectsTamperedBalance() {
        val payload = AriseBackupPayload(
            exportedAtEpochMs = 1000L,
            expectedBalanceSeconds = 500,
            preferences = AriseBackupPreferences(),
            exercises = emptyList(),
            routines = emptyList(),
            routineExercises = emptyList(),
            workoutSessions = emptyList(),
            workoutSets = emptyList(),
            personalRecords = emptyList(),
            creditLedger = listOf(
                CreditLedgerEntity(
                    id = 1L,
                    referenceId = "workout:1",
                    type = LedgerTransactionType.EARN_WORKOUT,
                    amountSeconds = 500,
                    balanceAfterSeconds = 500,
                    activityLabel = "Push-ups",
                    appPackageName = null,
                    appLabel = null,
                    localDate = "2026-04-06",
                    createdAtEpochMs = 1000L,
                    note = ""
                )
            ),
            walletSettings = emptyList(),
            restrictedApps = emptyList(),
            studyWhitelistApps = emptyList(),
            appUsageDaily = emptyList(),
            manualOverrides = emptyList(),
            tasks = emptyList(),
            focusSessions = emptyList(),
            restDays = emptyList(),
            sleepLogs = emptyList(),
            dailyReflections = emptyList(),
            notificationSettings = emptyList()
        )
        val tamperedJson = AriseBackupCodec.encode(payload)
            .replace(Regex("\"expectedBalanceSeconds\"\\s*:\\s*500"), "\"expectedBalanceSeconds\": 999")

        assertThrows(IllegalArgumentException::class.java) {
            AriseBackupCodec.decode(tamperedJson)
        }
    }
}
