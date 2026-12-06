package com.arise.app.ui.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.apps.InstalledAppsRepository
import com.arise.app.data.enforcement.EnforcementRepository
import com.arise.app.data.productivity.ProductivityRepository
import com.arise.app.data.training.WorkoutRepository
import com.arise.app.data.wallet.WalletRepository
import com.arise.app.domain.model.DailyMissionsStatus
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.InstalledAppInfo
import com.arise.app.domain.model.TaskPriority
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.productivity.DailyMissionsCalculator
import com.arise.app.domain.productivity.FocusRewardResult
import com.arise.app.domain.productivity.FocusStatsCalculator
import com.arise.app.domain.productivity.FocusStatsSummary
import com.arise.app.service.enforcement.BlockerServiceController
import com.arise.app.ui.animation.AnimationController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

enum class FocusSubTab(val label: String) {
    TIMER("Timer"),
    TASKS("Tasks"),
    STATS("Stats")
}

data class FocusUiState(
    val selectedSubTab: FocusSubTab = FocusSubTab.TIMER,
    val runningSession: FocusSession? = null,
    val allSessions: List<FocusSession> = emptyList(),
    val tasks: List<FocusTask> = emptyList(),
    val todayDateStr: String = "",
    val isRestDayToday: Boolean = false,
    val missions: DailyMissionsStatus = DailyMissionsStatus(false, false, false, 0, 0, false),
    val stats: FocusStatsSummary = FocusStatsSummary(),
    val walletSettings: WalletSettings = WalletSettings(),
    val restrictedPackageDefaults: Set<String> = emptySet(),
    val studyWhitelistPackages: Set<String> = emptySet(),
    val installableApps: List<InstalledAppInfo> = emptyList(),
    val lastCompletedReward: FocusRewardResult? = null,
    val priorityLimitMessage: String? = null
)

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val productivityRepository: ProductivityRepository,
    private val workoutRepository: WorkoutRepository,
    private val walletRepository: WalletRepository,
    private val enforcementRepository: EnforcementRepository,
    private val installedAppsRepository: InstalledAppsRepository,
    private val serviceController: BlockerServiceController,
    private val animationController: AnimationController,
    val clock: MonotonicClock
) : ViewModel() {

    private val subTabFlow = MutableStateFlow(FocusSubTab.TIMER)
    private val installableAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val priorityLimitMessageFlow = MutableStateFlow<String?>(null)

    private val productivityFlow = combine(
        productivityRepository.observeRunningFocusSession(),
        productivityRepository.observeAllFocusSessions(),
        productivityRepository.observeAllTasks(),
        productivityRepository.observeRestDayToday(),
        productivityRepository.lastCompletedReward
    ) { running, allSessions, tasks, restDay, reward ->
        ProductivityBundle(running, allSessions, tasks, restDay != null, reward)
    }

    private val contextFlow = combine(
        workoutRepository.observeCompletedSessions(),
        walletRepository.observeSettings(),
        enforcementRepository.observeRestrictedApps(),
        enforcementRepository.observeStudyWhitelist(),
        installableAppsFlow
    ) { workouts, settings, restricted, studyWhitelist, installedApps ->
        ContextBundle(
            workouts = workouts,
            settings = settings,
            restrictedPackages = restricted.map { it.packageName }.toSet(),
            studyWhitelistPackages = studyWhitelist.map { it.packageName }.toSet(),
            installedApps = installedApps
        )
    }

    val uiState: StateFlow<FocusUiState> = combine(
        subTabFlow,
        productivityFlow,
        contextFlow,
        priorityLimitMessageFlow
    ) { subTab, prod, ctx, limitMsg ->
        val today = Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        val missions = DailyMissionsCalculator.calculate(
            today = today,
            completedWorkouts = ctx.workouts,
            isRestDayToday = prod.isRestDayToday,
            focusSessions = prod.allSessions,
            tasks = prod.tasks
        )
        val stats = FocusStatsCalculator.summarize(
            sessions = prod.allSessions,
            today = today
        )

        FocusUiState(
            selectedSubTab = subTab,
            runningSession = prod.runningSession,
            allSessions = prod.allSessions,
            tasks = prod.tasks,
            todayDateStr = today.toString(),
            isRestDayToday = prod.isRestDayToday,
            missions = missions,
            stats = stats,
            walletSettings = ctx.settings,
            restrictedPackageDefaults = ctx.restrictedPackages,
            studyWhitelistPackages = ctx.studyWhitelistPackages,
            installableApps = ctx.installedApps,
            lastCompletedReward = prod.lastReward,
            priorityLimitMessage = limitMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FocusUiState()
    )

    private var lastCelebratedFocusSessionId: Long = -1L

    init {
        viewModelScope.launch {
            productivityRepository.reconcileActiveFocusIfExpired()
            installableAppsFlow.value = installedAppsRepository.getLaunchableApps()
        }
        viewModelScope.launch {
            productivityRepository.lastCompletedReward.collect { reward ->
                if (reward != null && !reward.alreadyCredited && reward.sessionId != lastCelebratedFocusSessionId) {
                    lastCelebratedFocusSessionId = reward.sessionId
                    if (reward.creditedSeconds >= 60) {
                        val newBalMin = reward.newBalanceSeconds / 60
                        val earnedMin = reward.creditedSeconds / 60
                        val prevBalSec = reward.newBalanceSeconds - reward.creditedSeconds
                        animationController.triggerCreditsEarned(
                            minutesEarned = earnedMin,
                            previousBalanceMinutes = prevBalSec / 60,
                            newBalanceMinutes = newBalMin
                        )
                        if (prevBalSec <= 0 && reward.newBalanceSeconds > 0) {
                            animationController.triggerAppUnlocked("Restricted Apps")
                        }
                    }
                }
            }
        }
    }

    fun selectSubTab(tab: FocusSubTab) {
        subTabFlow.value = tab
    }

    fun startFocus(
        durationMinutes: Int,
        linkedTask: FocusTask?,
        subjectTag: String,
        isStudyMode: Boolean,
        studyBlockedPackages: Set<String>
    ) {
        viewModelScope.launch {
            val blocked = if (isStudyMode) {
                studyBlockedPackages.ifEmpty { uiState.value.restrictedPackageDefaults }
            } else {
                emptySet()
            }
            productivityRepository.startFocusSession(
                durationMinutes = durationMinutes,
                linkedTask = linkedTask,
                subjectTag = subjectTag,
                isStudyMode = isStudyMode,
                studyBlockedPackages = blocked
            )
            if (isStudyMode && blocked.isNotEmpty()) {
                serviceController.ensureStartedForStudyMode()
            }
        }
    }

    fun interruptFocus() {
        viewModelScope.launch {
            productivityRepository.interruptActiveFocusSession()
        }
    }

    fun reconcileIfExpired() {
        viewModelScope.launch {
            productivityRepository.reconcileActiveFocusIfExpired()
        }
    }

    fun dismissRewardDialog() {
        productivityRepository.clearLastCompletedReward()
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

    fun saveTask(
        id: Long = 0L,
        title: String,
        notes: String,
        category: String,
        priority: TaskPriority,
        deadlineDate: String?
    ) {
        viewModelScope.launch {
            productivityRepository.saveTask(
                id = id,
                title = title,
                notes = notes,
                category = category,
                priority = priority,
                deadlineDate = deadlineDate
            )
        }
    }

    fun toggleTaskCompleted(taskId: Long) {
        val targetTask = uiState.value.tasks.firstOrNull { it.id == taskId }
        viewModelScope.launch {
            productivityRepository.toggleTaskCompleted(taskId)
            if (targetTask != null && !targetTask.isCompleted) {
                animationController.triggerTaskComplete(
                    taskTitle = targetTask.title,
                    rewardLabel = if (!targetTask.priorityForDate.isNullOrBlank()) "+30 XP" else "Done"
                )
            }
        }
    }

    fun toggleDailyPriority(taskId: Long) {
        viewModelScope.launch {
            val updated = productivityRepository.toggleDailyPriority(taskId)
            priorityLimitMessageFlow.value = if (!updated) {
                "You can pick up to 3 daily priorities. Unpin one first."
            } else {
                null
            }
        }
    }

    fun clearPriorityLimitMessage() {
        priorityLimitMessageFlow.value = null
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            productivityRepository.deleteTask(taskId)
        }
    }

    fun toggleRestDayToday() {
        viewModelScope.launch {
            productivityRepository.setRestDayToday(!uiState.value.isRestDayToday)
        }
    }

    private data class ProductivityBundle(
        val runningSession: FocusSession?,
        val allSessions: List<FocusSession>,
        val tasks: List<FocusTask>,
        val isRestDayToday: Boolean,
        val lastReward: FocusRewardResult?
    )

    private data class ContextBundle(
        val workouts: List<com.arise.app.domain.model.WorkoutSessionWithSets>,
        val settings: WalletSettings,
        val restrictedPackages: Set<String>,
        val studyWhitelistPackages: Set<String>,
        val installedApps: List<InstalledAppInfo>
    )
}
