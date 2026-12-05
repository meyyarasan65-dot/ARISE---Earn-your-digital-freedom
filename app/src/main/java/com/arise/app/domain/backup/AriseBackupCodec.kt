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
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class AriseBackupPreferences(
    val isDarkTheme: Boolean = true,
    val pollingIntervalSeconds: Int = 3,
    val isMonitoringEnabled: Boolean = false,
    val defaultRestSeconds: Int = 60,
    val autoStartRestAfterSet: Boolean = true
)

data class AriseBackupPayload(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val dbSchemaVersion: Int = 6,
    val exportedAtEpochMs: Long,
    val expectedBalanceSeconds: Int,
    val preferences: AriseBackupPreferences,
    val exercises: List<ExerciseEntity>,
    val routines: List<RoutineEntity>,
    val routineExercises: List<RoutineExerciseEntity>,
    val workoutSessions: List<WorkoutSessionEntity>,
    val workoutSets: List<WorkoutSetEntity>,
    val personalRecords: List<PersonalRecordEntity>,
    val creditLedger: List<CreditLedgerEntity>,
    val walletSettings: List<WalletSettingsEntity>,
    val restrictedApps: List<RestrictedAppEntity>,
    val studyWhitelistApps: List<StudyWhitelistAppEntity>,
    val appUsageDaily: List<AppUsageDailyEntity>,
    val manualOverrides: List<ManualOverrideEntity>,
    val tasks: List<TaskEntity>,
    val focusSessions: List<FocusSessionEntity>,
    val restDays: List<RestDayEntity>,
    val sleepLogs: List<SleepLogEntity>,
    val dailyReflections: List<DailyReflectionEntity>,
    val notificationSettings: List<NotificationSettingsEntity>,
    val goals: List<GoalEntity> = emptyList(),
    val goalMilestones: List<GoalMilestoneEntity> = emptyList(),
    val sleepRoutineSteps: List<SleepRoutineStepEntity> = emptyList()
) {
    companion object {
        const val APP_MARKER = "ARISE"
        const val CURRENT_FORMAT_VERSION = 1
    }
}

object AriseBackupCodec {

    fun defaultBackupFileName(date: LocalDate): String =
        "arise_backup_${date.format(DateTimeFormatter.BASIC_ISO_DATE)}.json"

    fun encode(payload: AriseBackupPayload): String {
        val root = linkedMapOf<String, Any?>(
            "app" to AriseBackupPayload.APP_MARKER,
            "formatVersion" to payload.formatVersion,
            "dbSchemaVersion" to payload.dbSchemaVersion,
            "exportedAtEpochMs" to payload.exportedAtEpochMs,
            "expectedBalanceSeconds" to payload.expectedBalanceSeconds,
            "preferences" to mapOf(
                "isDarkTheme" to payload.preferences.isDarkTheme,
                "pollingIntervalSeconds" to payload.preferences.pollingIntervalSeconds,
                "isMonitoringEnabled" to payload.preferences.isMonitoringEnabled,
                "defaultRestSeconds" to payload.preferences.defaultRestSeconds,
                "autoStartRestAfterSet" to payload.preferences.autoStartRestAfterSet
            ),
            "exercises" to payload.exercises.map {
                mapOf(
                    "id" to it.id,
                    "name" to it.name,
                    "category" to it.category.name,
                    "trackingType" to it.trackingType.name,
                    "targetSets" to it.targetSets,
                    "targetRepsOrSeconds" to it.targetRepsOrSeconds,
                    "restSeconds" to it.restSeconds,
                    "creditSecondsPerUnit" to it.creditSecondsPerUnit,
                    "notes" to it.notes,
                    "createdAtEpochMs" to it.createdAtEpochMs,
                    "updatedAtEpochMs" to it.updatedAtEpochMs
                )
            },
            "routines" to payload.routines.map {
                mapOf(
                    "id" to it.id,
                    "name" to it.name,
                    "notes" to it.notes,
                    "createdAtEpochMs" to it.createdAtEpochMs,
                    "updatedAtEpochMs" to it.updatedAtEpochMs
                )
            },
            "routineExercises" to payload.routineExercises.map {
                mapOf(
                    "id" to it.id,
                    "routineId" to it.routineId,
                    "exerciseId" to it.exerciseId,
                    "sortOrder" to it.sortOrder,
                    "overrideTargetSets" to it.overrideTargetSets,
                    "overrideTargetRepsOrSeconds" to it.overrideTargetRepsOrSeconds,
                    "overrideRestSeconds" to it.overrideRestSeconds
                )
            },
            "workoutSessions" to payload.workoutSessions.map {
                mapOf(
                    "id" to it.id,
                    "title" to it.title,
                    "routineId" to it.routineId,
                    "status" to it.status.name,
                    "startedAtEpochMs" to it.startedAtEpochMs,
                    "endedAtEpochMs" to it.endedAtEpochMs,
                    "activeDurationSeconds" to it.activeDurationSeconds,
                    "lastResumedElapsedMs" to it.lastResumedElapsedMs,
                    "accumulatedBeforeResumeSeconds" to it.accumulatedBeforeResumeSeconds,
                    "notes" to it.notes
                )
            },
            "workoutSets" to payload.workoutSets.map {
                mapOf(
                    "id" to it.id,
                    "sessionId" to it.sessionId,
                    "exerciseId" to it.exerciseId,
                    "exerciseNameSnapshot" to it.exerciseNameSnapshot,
                    "categorySnapshot" to it.categorySnapshot.name,
                    "trackingTypeSnapshot" to it.trackingTypeSnapshot.name,
                    "setOrder" to it.setOrder,
                    "repsOrSeconds" to it.repsOrSeconds,
                    "completedAtEpochMs" to it.completedAtEpochMs
                )
            },
            "personalRecords" to payload.personalRecords.map {
                mapOf(
                    "exerciseId" to it.exerciseId,
                    "bestSingleSetReps" to it.bestSingleSetReps,
                    "bestTotalReps" to it.bestTotalReps,
                    "longestDurationSeconds" to it.longestDurationSeconds,
                    "bestSetSessionId" to it.bestSetSessionId,
                    "bestTotalSessionId" to it.bestTotalSessionId,
                    "longestDurationSessionId" to it.longestDurationSessionId,
                    "updatedAtEpochMs" to it.updatedAtEpochMs
                )
            },
            "creditLedger" to payload.creditLedger.map {
                mapOf(
                    "id" to it.id,
                    "referenceId" to it.referenceId,
                    "type" to it.type.name,
                    "amountSeconds" to it.amountSeconds,
                    "balanceAfterSeconds" to it.balanceAfterSeconds,
                    "activityLabel" to it.activityLabel,
                    "appPackageName" to it.appPackageName,
                    "appLabel" to it.appLabel,
                    "localDate" to it.localDate,
                    "createdAtEpochMs" to it.createdAtEpochMs,
                    "note" to it.note
                )
            },
            "walletSettings" to payload.walletSettings.map {
                mapOf(
                    "id" to it.id,
                    "dailyWorkoutCapSeconds" to it.dailyWorkoutCapSeconds,
                    "dailyFocusCapSeconds" to it.dailyFocusCapSeconds,
                    "dailyEntertainmentCapSeconds" to it.dailyEntertainmentCapSeconds,
                    "perAppDailyCapSeconds" to it.perAppDailyCapSeconds,
                    "expirationMode" to it.expirationMode.name,
                    "maxCarryOverSeconds" to it.maxCarryOverSeconds,
                    "dailyOverrideLimit" to it.dailyOverrideLimit,
                    "focusReward25MinSeconds" to it.focusReward25MinSeconds,
                    "focusReward45MinSeconds" to it.focusReward45MinSeconds,
                    "focusReward50MinSeconds" to it.focusReward50MinSeconds,
                    "focusReward90MinSeconds" to it.focusReward90MinSeconds,
                    "focusCustomRewardPerMinuteSeconds" to it.focusCustomRewardPerMinuteSeconds,
                    "lastReconciledDate" to it.lastReconciledDate,
                    "lastNinetyPercentAlertDate" to it.lastNinetyPercentAlertDate,
                    "lastExhaustedAlertDate" to it.lastExhaustedAlertDate
                )
            },
            "restrictedApps" to payload.restrictedApps.map {
                mapOf(
                    "packageName" to it.packageName,
                    "appLabel" to it.appLabel,
                    "category" to it.category.name,
                    "perAppDailyCapSeconds" to it.perAppDailyCapSeconds,
                    "addedAtEpochMs" to it.addedAtEpochMs
                )
            },
            "studyWhitelistApps" to payload.studyWhitelistApps.map {
                mapOf(
                    "packageName" to it.packageName,
                    "appLabel" to it.appLabel,
                    "addedAtEpochMs" to it.addedAtEpochMs
                )
            },
            "appUsageDaily" to payload.appUsageDaily.map {
                mapOf(
                    "id" to it.id,
                    "packageName" to it.packageName,
                    "appLabel" to it.appLabel,
                    "localDate" to it.localDate,
                    "foregroundSeconds" to it.foregroundSeconds,
                    "launchCount" to it.launchCount,
                    "lastUsedEpochMs" to it.lastUsedEpochMs
                )
            },
            "manualOverrides" to payload.manualOverrides.map {
                mapOf(
                    "id" to it.id,
                    "packageName" to it.packageName,
                    "appLabel" to it.appLabel,
                    "localDate" to it.localDate,
                    "durationSeconds" to it.durationSeconds,
                    "reason" to it.reason,
                    "grantedAtEpochMs" to it.grantedAtEpochMs,
                    "expiresAtElapsedMs" to it.expiresAtElapsedMs
                )
            },
            "tasks" to payload.tasks.map {
                mapOf(
                    "id" to it.id,
                    "title" to it.title,
                    "notes" to it.notes,
                    "category" to it.category,
                    "priority" to it.priority.name,
                    "deadlineDate" to it.deadlineDate,
                    "isCompleted" to it.isCompleted,
                    "completedAtEpochMs" to it.completedAtEpochMs,
                    "priorityForDate" to it.priorityForDate,
                    "createdAtEpochMs" to it.createdAtEpochMs,
                    "updatedAtEpochMs" to it.updatedAtEpochMs
                )
            },
            "focusSessions" to payload.focusSessions.map {
                mapOf(
                    "id" to it.id,
                    "startedAtEpochMs" to it.startedAtEpochMs,
                    "endedAtEpochMs" to it.endedAtEpochMs,
                    "targetDurationSeconds" to it.targetDurationSeconds,
                    "actualDurationSeconds" to it.actualDurationSeconds,
                    "endElapsedRealtimeMs" to it.endElapsedRealtimeMs,
                    "linkedTaskId" to it.linkedTaskId,
                    "linkedTaskTitleSnapshot" to it.linkedTaskTitleSnapshot,
                    "subjectTag" to it.subjectTag,
                    "isStudyMode" to it.isStudyMode,
                    "studyBlockedPackagesCsv" to it.studyBlockedPackagesCsv,
                    "status" to it.status.name,
                    "localDate" to it.localDate,
                    "creditedSeconds" to it.creditedSeconds
                )
            },
            "restDays" to payload.restDays.map {
                mapOf(
                    "localDate" to it.localDate,
                    "note" to it.note,
                    "createdAtEpochMs" to it.createdAtEpochMs
                )
            },
            "sleepLogs" to payload.sleepLogs.map {
                mapOf(
                    "localDate" to it.localDate,
                    "completed" to it.completed,
                    "updatedAtEpochMs" to it.updatedAtEpochMs
                )
            },
            "dailyReflections" to payload.dailyReflections.map {
                mapOf(
                    "localDate" to it.localDate,
                    "content" to it.content,
                    "updatedAtEpochMs" to it.updatedAtEpochMs
                )
            },
            "notificationSettings" to payload.notificationSettings.map {
                mapOf(
                    "id" to it.id,
                    "workoutReminderEnabled" to it.workoutReminderEnabled,
                    "workoutHour" to it.workoutHour,
                    "workoutMinute" to it.workoutMinute,
                    "restTimerEndEnabled" to it.restTimerEndEnabled,
                    "focusCompleteEnabled" to it.focusCompleteEnabled,
                    "studyReminderEnabled" to it.studyReminderEnabled,
                    "studyHour" to it.studyHour,
                    "studyMinute" to it.studyMinute,
                    "allowanceWarningsEnabled" to it.allowanceWarningsEnabled,
                    "pendingPriorityDeadlineEnabled" to it.pendingPriorityDeadlineEnabled,
                    "priorityHour" to it.priorityHour,
                    "priorityMinute" to it.priorityMinute,
                    "bedtimeReminderEnabled" to it.bedtimeReminderEnabled,
                    "bedtimeHour" to it.bedtimeHour,
                    "bedtimeMinute" to it.bedtimeMinute,
                    "wakeUpReminderEnabled" to it.wakeUpReminderEnabled,
                    "wakeHour" to it.wakeHour,
                    "wakeMinute" to it.wakeMinute,
                    "dailyReflectionEnabled" to it.dailyReflectionEnabled,
                    "reflectionHour" to it.reflectionHour,
                    "reflectionMinute" to it.reflectionMinute
                )
            },
            "goals" to payload.goals.map {
                mapOf(
                    "id" to it.id,
                    "title" to it.title,
                    "description" to it.description,
                    "category" to it.category,
                    "targetDate" to it.targetDate,
                    "isCompleted" to it.isCompleted,
                    "completedAtEpochMs" to it.completedAtEpochMs,
                    "createdAtEpochMs" to it.createdAtEpochMs,
                    "updatedAtEpochMs" to it.updatedAtEpochMs
                )
            },
            "goalMilestones" to payload.goalMilestones.map {
                mapOf(
                    "id" to it.id,
                    "goalId" to it.goalId,
                    "title" to it.title,
                    "sortOrder" to it.sortOrder,
                    "isCompleted" to it.isCompleted,
                    "completedAtEpochMs" to it.completedAtEpochMs
                )
            },
            "sleepRoutineSteps" to payload.sleepRoutineSteps.map {
                mapOf(
                    "id" to it.id,
                    "title" to it.title,
                    "sortOrder" to it.sortOrder,
                    "lastCompletedDate" to it.lastCompletedDate,
                    "createdAtEpochMs" to it.createdAtEpochMs
                )
            }
        )
        return SimpleJson.encode(root)
    }

    fun decode(rawJson: String): AriseBackupPayload {
        val root = SimpleJson.parseObject(rawJson)
        val app = root.str("app")
        if (app != AriseBackupPayload.APP_MARKER) {
            throw IllegalArgumentException("Not a valid ARISE backup file.")
        }
        val formatVersion = root.int("formatVersion")
        if (formatVersion != AriseBackupPayload.CURRENT_FORMAT_VERSION) {
            throw IllegalArgumentException("Unsupported backup format version: $formatVersion")
        }

        val prefMap = root.obj("preferences")
        val preferences = AriseBackupPreferences(
            isDarkTheme = prefMap.bool("isDarkTheme", true),
            pollingIntervalSeconds = prefMap.int("pollingIntervalSeconds", 3),
            isMonitoringEnabled = prefMap.bool("isMonitoringEnabled", false),
            defaultRestSeconds = prefMap.int("defaultRestSeconds", 60),
            autoStartRestAfterSet = prefMap.bool("autoStartRestAfterSet", true)
        )

        val creditLedger = root.objList("creditLedger").map { m ->
            CreditLedgerEntity(
                id = m.long("id"),
                referenceId = m.str("referenceId"),
                type = LedgerTransactionType.valueOf(m.str("type")),
                amountSeconds = m.int("amountSeconds"),
                balanceAfterSeconds = m.int("balanceAfterSeconds"),
                activityLabel = m.str("activityLabel"),
                appPackageName = m.optStr("appPackageName"),
                appLabel = m.optStr("appLabel"),
                localDate = m.str("localDate"),
                createdAtEpochMs = m.long("createdAtEpochMs"),
                note = m.str("note", "")
            )
        }
        val expectedBalance = root.int("expectedBalanceSeconds", creditLedger.sumOf { it.amountSeconds })
        val actualLedgerSum = creditLedger.sumOf { it.amountSeconds }
        if (actualLedgerSum != expectedBalance) {
            throw IllegalArgumentException(
                "Backup ledger integrity check failed ($actualLedgerSum != $expectedBalance)."
            )
        }

        return AriseBackupPayload(
            formatVersion = formatVersion,
            dbSchemaVersion = root.int("dbSchemaVersion", 6),
            exportedAtEpochMs = root.long("exportedAtEpochMs"),
            expectedBalanceSeconds = expectedBalance,
            preferences = preferences,
            exercises = root.objList("exercises").map { m ->
                ExerciseEntity(
                    id = m.long("id"),
                    name = m.str("name"),
                    category = ExerciseCategory.valueOf(m.str("category")),
                    trackingType = ExerciseTrackingType.valueOf(m.str("trackingType")),
                    targetSets = m.int("targetSets"),
                    targetRepsOrSeconds = m.int("targetRepsOrSeconds"),
                    restSeconds = m.int("restSeconds"),
                    creditSecondsPerUnit = m.int("creditSecondsPerUnit"),
                    notes = m.str("notes", ""),
                    createdAtEpochMs = m.long("createdAtEpochMs"),
                    updatedAtEpochMs = m.long("updatedAtEpochMs")
                )
            },
            routines = root.objList("routines").map { m ->
                RoutineEntity(
                    id = m.long("id"),
                    name = m.str("name"),
                    notes = m.str("notes", ""),
                    createdAtEpochMs = m.long("createdAtEpochMs"),
                    updatedAtEpochMs = m.long("updatedAtEpochMs")
                )
            },
            routineExercises = root.objList("routineExercises").map { m ->
                RoutineExerciseEntity(
                    id = m.long("id"),
                    routineId = m.long("routineId"),
                    exerciseId = m.long("exerciseId"),
                    sortOrder = m.int("sortOrder"),
                    overrideTargetSets = m.optInt("overrideTargetSets"),
                    overrideTargetRepsOrSeconds = m.optInt("overrideTargetRepsOrSeconds"),
                    overrideRestSeconds = m.optInt("overrideRestSeconds")
                )
            },
            workoutSessions = root.objList("workoutSessions").map { m ->
                WorkoutSessionEntity(
                    id = m.long("id"),
                    title = m.str("title"),
                    routineId = m.optLong("routineId"),
                    status = WorkoutSessionStatus.valueOf(m.str("status")),
                    startedAtEpochMs = m.long("startedAtEpochMs"),
                    endedAtEpochMs = m.optLong("endedAtEpochMs"),
                    activeDurationSeconds = m.int("activeDurationSeconds"),
                    lastResumedElapsedMs = m.optLong("lastResumedElapsedMs"),
                    accumulatedBeforeResumeSeconds = m.int("accumulatedBeforeResumeSeconds"),
                    notes = m.str("notes", "")
                )
            },
            workoutSets = root.objList("workoutSets").map { m ->
                WorkoutSetEntity(
                    id = m.long("id"),
                    sessionId = m.long("sessionId"),
                    exerciseId = m.optLong("exerciseId"),
                    exerciseNameSnapshot = m.str("exerciseNameSnapshot"),
                    categorySnapshot = ExerciseCategory.valueOf(m.str("categorySnapshot")),
                    trackingTypeSnapshot = ExerciseTrackingType.valueOf(m.str("trackingTypeSnapshot")),
                    setOrder = m.int("setOrder"),
                    repsOrSeconds = m.int("repsOrSeconds"),
                    completedAtEpochMs = m.long("completedAtEpochMs")
                )
            },
            personalRecords = root.objList("personalRecords").map { m ->
                PersonalRecordEntity(
                    exerciseId = m.long("exerciseId"),
                    bestSingleSetReps = m.int("bestSingleSetReps"),
                    bestTotalReps = m.int("bestTotalReps"),
                    longestDurationSeconds = m.int("longestDurationSeconds"),
                    bestSetSessionId = m.optLong("bestSetSessionId"),
                    bestTotalSessionId = m.optLong("bestTotalSessionId"),
                    longestDurationSessionId = m.optLong("longestDurationSessionId"),
                    updatedAtEpochMs = m.long("updatedAtEpochMs")
                )
            },
            creditLedger = creditLedger,
            walletSettings = root.objList("walletSettings").map { m ->
                WalletSettingsEntity(
                    id = m.int("id", 1),
                    dailyWorkoutCapSeconds = m.int("dailyWorkoutCapSeconds"),
                    dailyFocusCapSeconds = m.int("dailyFocusCapSeconds"),
                    dailyEntertainmentCapSeconds = m.int("dailyEntertainmentCapSeconds"),
                    perAppDailyCapSeconds = m.int("perAppDailyCapSeconds"),
                    expirationMode = ExpirationMode.valueOf(m.str("expirationMode")),
                    maxCarryOverSeconds = m.int("maxCarryOverSeconds"),
                    dailyOverrideLimit = m.int("dailyOverrideLimit", 2),
                    focusReward25MinSeconds = m.int("focusReward25MinSeconds", 300),
                    focusReward45MinSeconds = m.int("focusReward45MinSeconds", 600),
                    focusReward50MinSeconds = m.int("focusReward50MinSeconds", 720),
                    focusReward90MinSeconds = m.int("focusReward90MinSeconds", 1500),
                    focusCustomRewardPerMinuteSeconds = m.int("focusCustomRewardPerMinuteSeconds", 12),
                    lastReconciledDate = m.optStr("lastReconciledDate"),
                    lastNinetyPercentAlertDate = m.optStr("lastNinetyPercentAlertDate"),
                    lastExhaustedAlertDate = m.optStr("lastExhaustedAlertDate")
                )
            },
            restrictedApps = root.objList("restrictedApps").map { m ->
                RestrictedAppEntity(
                    packageName = m.str("packageName"),
                    appLabel = m.str("appLabel"),
                    category = RestrictedAppCategory.valueOf(m.str("category")),
                    perAppDailyCapSeconds = m.optInt("perAppDailyCapSeconds"),
                    addedAtEpochMs = m.long("addedAtEpochMs")
                )
            },
            studyWhitelistApps = root.objList("studyWhitelistApps").map { m ->
                StudyWhitelistAppEntity(
                    packageName = m.str("packageName"),
                    appLabel = m.str("appLabel"),
                    addedAtEpochMs = m.long("addedAtEpochMs")
                )
            },
            appUsageDaily = root.objList("appUsageDaily").map { m ->
                AppUsageDailyEntity(
                    id = m.long("id"),
                    packageName = m.str("packageName"),
                    appLabel = m.str("appLabel"),
                    localDate = m.str("localDate"),
                    foregroundSeconds = m.int("foregroundSeconds"),
                    launchCount = m.int("launchCount"),
                    lastUsedEpochMs = m.long("lastUsedEpochMs")
                )
            },
            manualOverrides = root.objList("manualOverrides").map { m ->
                ManualOverrideEntity(
                    id = m.long("id"),
                    packageName = m.str("packageName"),
                    appLabel = m.str("appLabel"),
                    localDate = m.str("localDate"),
                    durationSeconds = m.int("durationSeconds"),
                    reason = m.str("reason"),
                    grantedAtEpochMs = m.long("grantedAtEpochMs"),
                    expiresAtElapsedMs = m.long("expiresAtElapsedMs")
                )
            },
            tasks = root.objList("tasks").map { m ->
                TaskEntity(
                    id = m.long("id"),
                    title = m.str("title"),
                    notes = m.str("notes", ""),
                    category = m.str("category", "Study"),
                    priority = TaskPriority.valueOf(m.str("priority")),
                    deadlineDate = m.optStr("deadlineDate"),
                    isCompleted = m.bool("isCompleted", false),
                    completedAtEpochMs = m.optLong("completedAtEpochMs"),
                    priorityForDate = m.optStr("priorityForDate"),
                    createdAtEpochMs = m.long("createdAtEpochMs"),
                    updatedAtEpochMs = m.long("updatedAtEpochMs")
                )
            },
            focusSessions = root.objList("focusSessions").map { m ->
                FocusSessionEntity(
                    id = m.long("id"),
                    startedAtEpochMs = m.long("startedAtEpochMs"),
                    endedAtEpochMs = m.optLong("endedAtEpochMs"),
                    targetDurationSeconds = m.int("targetDurationSeconds"),
                    actualDurationSeconds = m.int("actualDurationSeconds"),
                    endElapsedRealtimeMs = m.optLong("endElapsedRealtimeMs"),
                    linkedTaskId = m.optLong("linkedTaskId"),
                    linkedTaskTitleSnapshot = m.optStr("linkedTaskTitleSnapshot"),
                    subjectTag = m.str("subjectTag", ""),
                    isStudyMode = m.bool("isStudyMode", false),
                    studyBlockedPackagesCsv = m.str("studyBlockedPackagesCsv", ""),
                    status = FocusSessionStatus.valueOf(m.str("status")),
                    localDate = m.str("localDate"),
                    creditedSeconds = m.int("creditedSeconds", 0)
                )
            },
            restDays = root.objList("restDays").map { m ->
                RestDayEntity(
                    localDate = m.str("localDate"),
                    note = m.str("note", ""),
                    createdAtEpochMs = m.long("createdAtEpochMs")
                )
            },
            sleepLogs = root.objList("sleepLogs").map { m ->
                SleepLogEntity(
                    localDate = m.str("localDate"),
                    completed = m.bool("completed", false),
                    updatedAtEpochMs = m.long("updatedAtEpochMs")
                )
            },
            dailyReflections = root.objList("dailyReflections").map { m ->
                DailyReflectionEntity(
                    localDate = m.str("localDate"),
                    content = m.str("content", ""),
                    updatedAtEpochMs = m.long("updatedAtEpochMs")
                )
            },
            notificationSettings = root.objList("notificationSettings").map { m ->
                NotificationSettingsEntity(
                    id = m.int("id", 1),
                    workoutReminderEnabled = m.bool("workoutReminderEnabled", false),
                    workoutHour = m.int("workoutHour", 8),
                    workoutMinute = m.int("workoutMinute", 0),
                    restTimerEndEnabled = m.bool("restTimerEndEnabled", true),
                    focusCompleteEnabled = m.bool("focusCompleteEnabled", true),
                    studyReminderEnabled = m.bool("studyReminderEnabled", false),
                    studyHour = m.int("studyHour", 18),
                    studyMinute = m.int("studyMinute", 0),
                    allowanceWarningsEnabled = m.bool("allowanceWarningsEnabled", true),
                    pendingPriorityDeadlineEnabled = m.bool("pendingPriorityDeadlineEnabled", false),
                    priorityHour = m.int("priorityHour", 19),
                    priorityMinute = m.int("priorityMinute", 0),
                    bedtimeReminderEnabled = m.bool("bedtimeReminderEnabled", false),
                    bedtimeHour = m.int("bedtimeHour", 22),
                    bedtimeMinute = m.int("bedtimeMinute", 30),
                    wakeUpReminderEnabled = m.bool("wakeUpReminderEnabled", false),
                    wakeHour = m.int("wakeHour", 6),
                    wakeMinute = m.int("wakeMinute", 30),
                    dailyReflectionEnabled = m.bool("dailyReflectionEnabled", false),
                    reflectionHour = m.int("reflectionHour", 21),
                    reflectionMinute = m.int("reflectionMinute", 0)
                )
            },
            goals = root.objList("goals").map { m ->
                GoalEntity(
                    id = m.long("id"),
                    title = m.str("title"),
                    description = m.str("description", ""),
                    category = m.str("category", "Discipline"),
                    targetDate = m.optStr("targetDate"),
                    isCompleted = m.bool("isCompleted", false),
                    completedAtEpochMs = m.optLong("completedAtEpochMs"),
                    createdAtEpochMs = m.long("createdAtEpochMs"),
                    updatedAtEpochMs = m.long("updatedAtEpochMs")
                )
            },
            goalMilestones = root.objList("goalMilestones").map { m ->
                GoalMilestoneEntity(
                    id = m.long("id"),
                    goalId = m.long("goalId"),
                    title = m.str("title"),
                    sortOrder = m.int("sortOrder"),
                    isCompleted = m.bool("isCompleted", false),
                    completedAtEpochMs = m.optLong("completedAtEpochMs")
                )
            },
            sleepRoutineSteps = root.objList("sleepRoutineSteps").map { m ->
                SleepRoutineStepEntity(
                    id = m.long("id"),
                    title = m.str("title"),
                    sortOrder = m.int("sortOrder"),
                    lastCompletedDate = m.optStr("lastCompletedDate"),
                    createdAtEpochMs = m.long("createdAtEpochMs")
                )
            }
        )
    }
}

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.obj(key: String): Map<String, Any?> =
    (this[key] as? Map<String, Any?>) ?: emptyMap()

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.objList(key: String): List<Map<String, Any?>> =
    (this[key] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()

private fun Map<String, Any?>.str(key: String, default: String? = null): String =
    (this[key] as? String) ?: default ?: throw IllegalArgumentException("Missing string field '$key'")

private fun Map<String, Any?>.optStr(key: String): String? =
    this[key] as? String

private fun Map<String, Any?>.long(key: String, default: Long? = null): Long =
    (this[key] as? Number)?.toLong() ?: default ?: throw IllegalArgumentException("Missing long field '$key'")

private fun Map<String, Any?>.optLong(key: String): Long? =
    (this[key] as? Number)?.toLong()

private fun Map<String, Any?>.int(key: String, default: Int? = null): Int =
    (this[key] as? Number)?.toInt() ?: default ?: throw IllegalArgumentException("Missing int field '$key'")

private fun Map<String, Any?>.optInt(key: String): Int? =
    (this[key] as? Number)?.toInt()

private fun Map<String, Any?>.bool(key: String, default: Boolean): Boolean =
    (this[key] as? Boolean) ?: default
