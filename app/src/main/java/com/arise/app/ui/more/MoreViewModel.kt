package com.arise.app.ui.more

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.data.apps.InstalledAppsRepository
import com.arise.app.data.backup.BackupRepository
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.data.enforcement.EnforcementRepository
import com.arise.app.data.progress.ProgressRepository
import com.arise.app.data.training.ExerciseRepository
import com.arise.app.data.wallet.WalletRepository
import com.arise.app.domain.model.BlockerConfig
import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.InstalledAppInfo
import com.arise.app.domain.model.NotificationPreferences
import com.arise.app.domain.model.RestrictedApp
import com.arise.app.domain.model.RestrictedAppCategory
import com.arise.app.domain.model.StudyWhitelistApp
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.service.timer.RestTimerController
import com.arise.app.service.timer.RestTimerState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import javax.inject.Inject

data class MoreUiState(
    val blockerConfig: BlockerConfig = BlockerConfig(),
    val restTimerState: RestTimerState = RestTimerState(),
    val walletSettings: WalletSettings = WalletSettings(),
    val balanceSeconds: Int = 0,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val exercises: List<Exercise> = emptyList(),
    val restrictedApps: List<RestrictedApp> = emptyList(),
    val studyWhitelistApps: List<StudyWhitelistApp> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false
)

private data class MoreActionState(
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false
)

@HiltViewModel
class MoreViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val blockerPreferencesRepository: BlockerPreferencesRepository,
    private val restTimerController: RestTimerController,
    private val walletRepository: WalletRepository,
    private val progressRepository: ProgressRepository,
    private val exerciseRepository: ExerciseRepository,
    private val enforcementRepository: EnforcementRepository,
    private val installedAppsRepository: InstalledAppsRepository,
    private val backupRepository: BackupRepository
) : ViewModel() {

    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val actionStateFlow = MutableStateFlow(MoreActionState())

    val uiState: StateFlow<MoreUiState> = combine(
        listOf(
            blockerPreferencesRepository.config,
            restTimerController.state,
            walletRepository.observeSettings(),
            walletRepository.observeBalanceSeconds(),
            progressRepository.observeNotificationPreferences(),
            exerciseRepository.observeExercises(),
            enforcementRepository.observeRestrictedApps(),
            enforcementRepository.observeStudyWhitelist(),
            installedAppsFlow,
            actionStateFlow
        )
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val actionState = values[9] as MoreActionState
        @Suppress("UNCHECKED_CAST")
        MoreUiState(
            blockerConfig = values[0] as BlockerConfig,
            restTimerState = values[1] as RestTimerState,
            walletSettings = values[2] as WalletSettings,
            balanceSeconds = values[3] as Int,
            notificationPreferences = values[4] as NotificationPreferences,
            exercises = values[5] as List<Exercise>,
            restrictedApps = values[6] as List<RestrictedApp>,
            studyWhitelistApps = values[7] as List<StudyWhitelistApp>,
            installedApps = values[8] as List<InstalledAppInfo>,
            isBusy = actionState.isBusy,
            feedbackMessage = actionState.feedbackMessage,
            feedbackIsError = actionState.feedbackIsError
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MoreUiState()
        )

    fun refreshInstalledApps() {
        viewModelScope.launch {
            if (installedAppsFlow.value.isEmpty()) {
                installedAppsFlow.value = installedAppsRepository.getLaunchableApps()
            }
        }
    }

    fun setDarkTheme(isDark: Boolean) {
        blockerPreferencesRepository.setDarkTheme(isDark)
    }

    fun setPollingIntervalSeconds(seconds: Int) {
        blockerPreferencesRepository.setPollingIntervalSeconds(seconds)
    }

    fun setDefaultRestSeconds(seconds: Int) {
        restTimerController.setDefaultRestSeconds(seconds)
    }

    fun setAutoStartRestAfterSet(autoStart: Boolean) {
        restTimerController.setAutoStartAfterSet(autoStart)
    }

    fun updateWalletSettings(settings: WalletSettings) {
        viewModelScope.launch {
            walletRepository.updateSettings(settings)
        }
    }

    fun updateFocusRates(
        rate25MinSec: Int,
        rate45MinSec: Int,
        rate50MinSec: Int,
        rate90MinSec: Int,
        customPerMinSec: Int
    ) {
        viewModelScope.launch {
            val current = walletRepository.getSettings()
            walletRepository.updateSettings(
                current.copy(
                    focusReward25MinSeconds = rate25MinSec.coerceAtLeast(0),
                    focusReward45MinSeconds = rate45MinSec.coerceAtLeast(0),
                    focusReward50MinSeconds = rate50MinSec.coerceAtLeast(0),
                    focusReward90MinSeconds = rate90MinSec.coerceAtLeast(0),
                    focusCustomRewardPerMinuteSeconds = customPerMinSec.coerceAtLeast(0)
                )
            )
        }
    }

    fun updateExerciseRate(exercise: Exercise, newRateSeconds: Int) {
        viewModelScope.launch {
            exerciseRepository.saveExercise(
                exercise.copy(creditSecondsPerUnit = newRateSeconds.coerceAtLeast(0))
            )
        }
    }

    fun updateNotificationPreferences(prefs: NotificationPreferences) {
        viewModelScope.launch {
            progressRepository.updateNotificationPreferences(prefs)
        }
    }

    fun toggleRestrictedApp(app: InstalledAppInfo) {
        if (app.isEssential) return
        viewModelScope.launch {
            val existing = uiState.value.restrictedApps.any { it.packageName == app.packageName }
            if (existing) {
                enforcementRepository.removeRestrictedApp(app.packageName)
            } else {
                enforcementRepository.addOrUpdateRestrictedApp(
                    packageName = app.packageName,
                    appLabel = app.label,
                    category = RestrictedAppCategory.OTHER,
                    perAppDailyCapSeconds = null
                )
            }
        }
    }

    fun toggleStudyWhitelist(app: InstalledAppInfo) {
        if (app.isEssential) return
        viewModelScope.launch {
            val existing = uiState.value.studyWhitelistApps.any { it.packageName == app.packageName }
            if (existing) {
                enforcementRepository.removeFromStudyWhitelist(app.packageName)
            } else {
                enforcementRepository.addToStudyWhitelist(app.packageName, app.label)
            }
        }
    }

    fun suggestedBackupFileName(): String = backupRepository.suggestedBackupFileName()

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            actionStateFlow.value = MoreActionState(isBusy = true)
            try {
                val json = backupRepository.exportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(StandardCharsets.UTF_8))
                        out.flush()
                    } ?: error("Unable to open destination file for writing.")
                }
                actionStateFlow.value = MoreActionState(
                    isBusy = false,
                    feedbackMessage = "Backup exported (${json.length} bytes).",
                    feedbackIsError = false
                )
            } catch (e: Exception) {
                actionStateFlow.value = MoreActionState(
                    isBusy = false,
                    feedbackMessage = "Backup export failed: ${e.message ?: "unknown error"}",
                    feedbackIsError = true
                )
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            actionStateFlow.value = MoreActionState(isBusy = true)
            try {
                val rawJson = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes().toString(StandardCharsets.UTF_8)
                    } ?: error("Unable to open selected backup file.")
                }
                val result = backupRepository.restoreBackupJson(rawJson)
                actionStateFlow.value = MoreActionState(
                    isBusy = false,
                    feedbackMessage = "Restored ${result.restoredRecordsCount} records • Balance: ${
                        CreditFormatters.formatSeconds(result.restoredBalanceSeconds)
                    }",
                    feedbackIsError = false
                )
            } catch (e: Exception) {
                actionStateFlow.value = MoreActionState(
                    isBusy = false,
                    feedbackMessage = "Restore failed: ${e.message ?: "invalid backup file"}",
                    feedbackIsError = true
                )
            }
        }
    }

    fun deleteAllPersonalData() {
        viewModelScope.launch {
            actionStateFlow.value = MoreActionState(isBusy = true)
            try {
                backupRepository.deleteAllPersonalData()
                actionStateFlow.value = MoreActionState(
                    isBusy = false,
                    feedbackMessage = "All personal data cleared and scheduled alarms cancelled.",
                    feedbackIsError = false
                )
            } catch (e: Exception) {
                actionStateFlow.value = MoreActionState(
                    isBusy = false,
                    feedbackMessage = "Clear failed: ${e.message ?: "unknown error"}",
                    feedbackIsError = true
                )
            }
        }
    }

    fun restoreStarterExercises() {
        viewModelScope.launch {
            backupRepository.restoreStarterExercises()
            actionStateFlow.value = MoreActionState(
                isBusy = false,
                feedbackMessage = "Starter exercises and routines loaded.",
                feedbackIsError = false
            )
        }
    }

    fun clearFeedback() {
        actionStateFlow.value = actionStateFlow.value.copy(feedbackMessage = null)
    }
}
