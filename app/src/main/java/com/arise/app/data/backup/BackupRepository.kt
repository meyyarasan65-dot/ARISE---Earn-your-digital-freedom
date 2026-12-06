package com.arise.app.data.backup

import androidx.room.withTransaction
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.data.db.AriseDatabase
import com.arise.app.data.db.dao.BackupDao
import com.arise.app.data.db.dao.CreditLedgerDao
import com.arise.app.data.phase7.Phase7Repository
import com.arise.app.data.progress.ProgressRepository
import com.arise.app.data.training.ExerciseRepository
import com.arise.app.domain.backup.AriseBackupCodec
import com.arise.app.domain.backup.AriseBackupPayload
import com.arise.app.domain.backup.AriseBackupPreferences
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.service.enforcement.BlockerServiceController
import com.arise.app.service.timer.FocusTimerController
import com.arise.app.service.timer.ReminderAlarmScheduler
import com.arise.app.service.timer.RestTimerController
import com.arise.app.service.timer.RestTimerState
import com.arise.app.service.worker.ExpiryScheduler
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class BackupRestoreResult(
    val restoredRecordsCount: Int,
    val restoredBalanceSeconds: Int
)

@Singleton
class BackupRepository @Inject constructor(
    private val database: AriseDatabase,
    private val backupDao: BackupDao,
    private val creditLedgerDao: CreditLedgerDao,
    private val blockerPreferencesRepository: BlockerPreferencesRepository,
    private val restTimerController: RestTimerController,
    private val focusTimerController: FocusTimerController,
    private val reminderAlarmScheduler: ReminderAlarmScheduler,
    private val progressRepository: ProgressRepository,
    private val expiryScheduler: ExpiryScheduler,
    private val blockerServiceController: BlockerServiceController,
    private val exerciseRepository: ExerciseRepository,
    private val phase7Repository: Phase7Repository,
    private val clock: MonotonicClock
) {
    fun suggestedBackupFileName(): String {
        val today = Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return AriseBackupCodec.defaultBackupFileName(today)
    }

    suspend fun exportBackupJson(): String {
        val blockerConfig = blockerPreferencesRepository.config.value
        val restState = restTimerController.state.value
        val preferences = AriseBackupPreferences(
            isDarkTheme = blockerConfig.isDarkTheme,
            pollingIntervalSeconds = blockerConfig.pollingIntervalSeconds,
            isMonitoringEnabled = blockerConfig.isEnabled,
            defaultRestSeconds = restState.defaultRestSeconds,
            autoStartRestAfterSet = restState.autoStartAfterSet
        )

        val payload = database.withTransaction {
            val expectedBalance = creditLedgerDao.getBalanceSeconds()
            AriseBackupPayload(
                exportedAtEpochMs = clock.wallTimeMs(),
                expectedBalanceSeconds = expectedBalance,
                preferences = preferences,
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
        }
        return AriseBackupCodec.encode(payload)
    }

    suspend fun restoreBackupJson(rawJson: String): BackupRestoreResult {
        val payload = AriseBackupCodec.decode(rawJson)

        val previousFocusSessions = backupDao.getAllFocusSessions()
        previousFocusSessions.forEach { focusTimerController.cancelCompletionAlarm(it.id) }
        restTimerController.skip()

        database.withTransaction {
            backupDao.clearAllTablesInOrder()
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

            val actualBalance = creditLedgerDao.getBalanceSeconds()
            if (actualBalance != payload.expectedBalanceSeconds) {
                throw IllegalStateException(
                    "Restored balance mismatch ($actualBalance != ${payload.expectedBalanceSeconds})."
                )
            }
        }

        blockerPreferencesRepository.resetToDefaults()
        blockerPreferencesRepository.setDarkTheme(payload.preferences.isDarkTheme)
        blockerPreferencesRepository.setPollingIntervalSeconds(payload.preferences.pollingIntervalSeconds)
        blockerPreferencesRepository.setMonitoringEnabled(payload.preferences.isMonitoringEnabled)
        restTimerController.setDefaultRestSeconds(payload.preferences.defaultRestSeconds)
        restTimerController.setAutoStartAfterSet(payload.preferences.autoStartRestAfterSet)
        exerciseRepository.setAutoSeedSuppressed(payload.exercises.isEmpty())
        phase7Repository.setDefaultSleepSeedSuppressed(payload.sleepRoutineSteps.isEmpty())

        progressRepository.resetXpBaseline()
        progressRepository.syncScheduledReminders()
        expiryScheduler.schedule()

        val nowElapsed = clock.elapsedRealtimeMs()
        payload.focusSessions
            .firstOrNull { it.status == FocusSessionStatus.RUNNING }
            ?.let { running ->
                val endElapsed = running.endElapsedRealtimeMs
                if (endElapsed != null && endElapsed > nowElapsed) {
                    focusTimerController.scheduleCompletionAlarm(running.id, endElapsed)
                }
            }

        val hasRunningStudy = payload.focusSessions.any {
            it.status == FocusSessionStatus.RUNNING && it.isStudyMode && it.studyBlockedPackagesCsv.isNotBlank()
        }
        if (payload.preferences.isMonitoringEnabled || hasRunningStudy) {
            blockerServiceController.ensureStartedIfNeeded()
        } else {
            blockerServiceController.stopService()
        }

        return BackupRestoreResult(
            restoredRecordsCount = countRecords(payload),
            restoredBalanceSeconds = payload.expectedBalanceSeconds
        )
    }

    suspend fun deleteAllPersonalData() {
        val previousFocusSessions = backupDao.getAllFocusSessions()
        previousFocusSessions.forEach { focusTimerController.cancelCompletionAlarm(it.id) }
        restTimerController.skip()
        reminderAlarmScheduler.cancelAll()
        expiryScheduler.cancelScheduled()
        blockerServiceController.stopService()

        database.withTransaction {
            backupDao.clearAllTablesInOrder()
        }

        blockerPreferencesRepository.resetToDefaults()
        restTimerController.setDefaultRestSeconds(RestTimerState.DEFAULT_REST_SECONDS)
        restTimerController.setAutoStartAfterSet(true)
        exerciseRepository.setAutoSeedSuppressed(true)
        phase7Repository.setDefaultSleepSeedSuppressed(true)
        progressRepository.resetXpBaseline()
    }

    suspend fun restoreStarterExercises() {
        exerciseRepository.restoreStarterExercises()
    }

    private fun countRecords(payload: AriseBackupPayload): Int =
        payload.exercises.size +
            payload.routines.size +
            payload.routineExercises.size +
            payload.workoutSessions.size +
            payload.workoutSets.size +
            payload.personalRecords.size +
            payload.creditLedger.size +
            payload.walletSettings.size +
            payload.restrictedApps.size +
            payload.studyWhitelistApps.size +
            payload.appUsageDaily.size +
            payload.manualOverrides.size +
            payload.tasks.size +
            payload.focusSessions.size +
            payload.restDays.size +
            payload.sleepLogs.size +
            payload.dailyReflections.size +
            payload.notificationSettings.size +
            payload.goals.size +
            payload.goalMilestones.size +
            payload.sleepRoutineSteps.size
}
