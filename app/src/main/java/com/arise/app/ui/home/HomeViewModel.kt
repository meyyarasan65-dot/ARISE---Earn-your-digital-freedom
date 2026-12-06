package com.arise.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.core.permissions.OemBackgroundGuidance
import com.arise.app.core.permissions.PermissionHelper
import com.arise.app.core.permissions.PermissionStatusSnapshot
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.apps.InstalledAppsRepository
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.data.enforcement.EnforcementRepository
import com.arise.app.data.productivity.ProductivityRepository
import com.arise.app.data.progress.ProgressRepository
import com.arise.app.data.wallet.WalletRepository
import com.arise.app.domain.blocker.UsageOverviewStats
import com.arise.app.domain.blocker.UsageStatsAnalytics
import com.arise.app.domain.model.AppUsageDaily
import com.arise.app.domain.model.BlockerConfig
import com.arise.app.domain.model.InstalledAppInfo
import com.arise.app.domain.model.ManualOverrideRecord
import com.arise.app.domain.model.NotificationPreferences
import com.arise.app.domain.model.RestrictedApp
import com.arise.app.domain.model.RestrictedAppCategory
import com.arise.app.domain.model.ServiceHealthState
import com.arise.app.domain.model.StudyWhitelistApp
import com.arise.app.domain.model.TaskPriority
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.progress.DashboardProgressSummary
import com.arise.app.service.enforcement.BlockerServiceController
import com.arise.app.service.timer.RestTimerController
import com.arise.app.service.timer.RestTimerState
import com.arise.app.ui.animation.AnimationController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

enum class HomeSubTab(val label: String) {
    OVERVIEW("Dashboard"),
    APPS("Apps"),
    USAGE("Usage")
}

enum class AppListFilter(val label: String) {
    ALL("All apps"),
    RESTRICTED("Restricted"),
    STUDY("Study whitelist")
}

data class HomeUiState(
    val selectedSubTab: HomeSubTab = HomeSubTab.OVERVIEW,
    val config: BlockerConfig = BlockerConfig(),
    val serviceHealth: ServiceHealthState = ServiceHealthState(),
    val permissions: PermissionStatusSnapshot = PermissionStatusSnapshot(
        usageAccessGranted = false,
        overlayGranted = false,
        notificationsGranted = false,
        batteryOptimizationIgnored = false
    ),
    val balanceSeconds: Int = 0,
    val spentTodaySeconds: Int = 0,
    val walletSettings: WalletSettings = WalletSettings(),
    val dashboard: DashboardProgressSummary? = null,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val restTimerState: RestTimerState = RestTimerState(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val restrictedApps: Map<String, RestrictedApp> = emptyMap(),
    val studyWhitelistPackages: Set<String> = emptySet(),
    val todayAppUsageSecondsByPkg: Map<String, Int> = emptyMap(),
    val appFilter: AppListFilter = AppListFilter.ALL,
    val searchQuery: String = "",
    val isLoadingApps: Boolean = true,
    val weeklyUsageMode: Boolean = false,
    val usageStats: UsageOverviewStats = UsageOverviewStats(0, 0, 0, emptyList()),
    val todayOverrides: List<ManualOverrideRecord> = emptyList(),
    val recentOverrides: List<ManualOverrideRecord> = emptyList(),
    val oemGuidance: OemBackgroundGuidance = OemBackgroundGuidance("", emptyList())
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val preferencesRepository: BlockerPreferencesRepository,
    private val installedAppsRepository: InstalledAppsRepository,
    private val enforcementRepository: EnforcementRepository,
    private val walletRepository: WalletRepository,
    private val progressRepository: ProgressRepository,
    private val productivityRepository: ProductivityRepository,
    private val restTimerController: RestTimerController,
    private val serviceController: BlockerServiceController,
    private val animationController: AnimationController,
    val permissionHelper: PermissionHelper,
    val clock: MonotonicClock
) : ViewModel() {

    private val subTabFlow = MutableStateFlow(HomeSubTab.OVERVIEW)
    private val permissionsFlow = MutableStateFlow(permissionHelper.snapshot())
    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val searchQueryFlow = MutableStateFlow("")
    private val appFilterFlow = MutableStateFlow(AppListFilter.ALL)
    private val isLoadingAppsFlow = MutableStateFlow(true)
    private val weeklyUsageModeFlow = MutableStateFlow(false)

    private val walletSnapshotFlow = combine(
        walletRepository.observeBalanceSeconds(),
        walletRepository.observeSpentTodaySeconds(),
        walletRepository.observeSettings()
    ) { balance, spentToday, settings ->
        Triple(balance, spentToday, settings)
    }

    private val enforcementSnapshotFlow = combine(
        enforcementRepository.observeRestrictedApps(),
        enforcementRepository.observeStudyWhitelist(),
        enforcementRepository.observeRecentUsage(days = 7),
        enforcementRepository.observeTodayOverrides(),
        enforcementRepository.observeRecentOverrides()
    ) { restricted, study, usageRows, todayOverrides, recentOverrides ->
        EnforcementUiBundle(
            restricted = restricted,
            study = study,
            usageRows = usageRows,
            todayOverrides = todayOverrides,
            recentOverrides = recentOverrides
        )
    }

    private val progressBundleFlow = combine(
        progressRepository.observeDashboardProgress(),
        progressRepository.observeNotificationPreferences(),
        restTimerController.state
    ) { dashboard, notifPrefs, restTimer ->
        Triple(dashboard, notifPrefs, restTimer)
    }

    private val uiFiltersFlow = combine(
        subTabFlow,
        appFilterFlow,
        searchQueryFlow,
        isLoadingAppsFlow,
        weeklyUsageModeFlow
    ) { tab, appFilter, query, loading, weeklyUsage ->
        UiFilterBundle(tab, appFilter, query, loading, weeklyUsage)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        preferencesRepository.config,
        preferencesRepository.serviceHealth,
        permissionsFlow,
        installedAppsFlow,
        walletSnapshotFlow,
        enforcementSnapshotFlow,
        progressBundleFlow,
        uiFiltersFlow
    ) { values ->
        val config = values[0] as BlockerConfig
        val health = values[1] as ServiceHealthState
        val permissions = values[2] as PermissionStatusSnapshot
        @Suppress("UNCHECKED_CAST")
        val allApps = values[3] as List<InstalledAppInfo>
        @Suppress("UNCHECKED_CAST")
        val walletTuple = values[4] as Triple<Int, Int, WalletSettings>
        val enf = values[5] as EnforcementUiBundle
        @Suppress("UNCHECKED_CAST")
        val progressTuple = values[6] as Triple<DashboardProgressSummary, NotificationPreferences, RestTimerState>
        val filters = values[7] as UiFilterBundle

        val restrictedMap = enf.restricted.associateBy { it.packageName }
        val studySet = enf.study.map { it.packageName }.toSet()

        val query = filters.query.trim().lowercase()
        val filteredApps = allApps.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.label.lowercase().contains(query) ||
                app.packageName.lowercase().contains(query)
            val matchesFilter = when (filters.appFilter) {
                AppListFilter.ALL -> true
                AppListFilter.RESTRICTED -> app.packageName in restrictedMap
                AppListFilter.STUDY -> app.packageName in studySet
            }
            matchesQuery && matchesFilter
        }

        val today = Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val todayStr = today.toString()
        val usageStats = UsageStatsAnalytics.summarize(
            rows = enf.usageRows,
            restrictedPackages = restrictedMap.keys,
            today = today,
            weeklyMode = filters.weeklyUsage
        )
        val todayUsageMap = enf.usageRows
            .filter { it.localDate == todayStr }
            .associate { it.packageName to it.foregroundSeconds }

        HomeUiState(
            selectedSubTab = filters.tab,
            config = config,
            serviceHealth = health,
            permissions = permissions,
            balanceSeconds = walletTuple.first,
            spentTodaySeconds = walletTuple.second,
            walletSettings = walletTuple.third,
            dashboard = progressTuple.first,
            notificationPreferences = progressTuple.second,
            restTimerState = progressTuple.third,
            installedApps = filteredApps,
            restrictedApps = restrictedMap,
            studyWhitelistPackages = studySet,
            todayAppUsageSecondsByPkg = todayUsageMap,
            appFilter = filters.appFilter,
            searchQuery = filters.query,
            isLoadingApps = filters.loading,
            weeklyUsageMode = filters.weeklyUsage,
            usageStats = usageStats,
            todayOverrides = enf.todayOverrides,
            recentOverrides = enf.recentOverrides,
            oemGuidance = permissionHelper.oemBackgroundGuidance()
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            permissions = permissionHelper.snapshot(),
            oemGuidance = permissionHelper.oemBackgroundGuidance()
        )
    )

    init {
        viewModelScope.launch {
            enforcementRepository.importLegacyPhase0RestrictedAppsIfNeeded()
        }
        loadApps()
    }

    fun selectSubTab(tab: HomeSubTab) {
        subTabFlow.value = tab
    }

    fun selectAppFilter(filter: AppListFilter) {
        appFilterFlow.value = filter
    }

    fun setWeeklyUsageMode(weekly: Boolean) {
        weeklyUsageModeFlow.value = weekly
    }

    fun refreshState() {
        permissionsFlow.value = permissionHelper.snapshot()
        serviceController.ensureStartedIfNeeded()
    }

    fun loadApps() {
        viewModelScope.launch {
            isLoadingAppsFlow.value = true
            installedAppsFlow.value = installedAppsRepository.getLaunchableApps()
            isLoadingAppsFlow.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun toggleEnforcement() {
        val current = preferencesRepository.config.value
        if (current.isEnabled) {
            preferencesRepository.setMonitoringEnabled(false)
            serviceController.stopService()
        } else {
            if (!permissionHelper.snapshot().coreBlockingReady) return
            preferencesRepository.setMonitoringEnabled(true)
            serviceController.startService()
        }
    }

    fun restartService() {
        if (!permissionHelper.snapshot().coreBlockingReady) return
        preferencesRepository.setMonitoringEnabled(true)
        serviceController.startService()
    }

    fun setPollingIntervalSeconds(seconds: Int) {
        preferencesRepository.setPollingIntervalSeconds(seconds)
    }

    fun saveRestrictedApp(
        packageName: String,
        appLabel: String,
        category: RestrictedAppCategory,
        perAppCapMinutes: Int?
    ) {
        viewModelScope.launch {
            val capSec = perAppCapMinutes?.takeIf { it > 0 }?.times(60)
            enforcementRepository.addOrUpdateRestrictedApp(
                packageName = packageName,
                appLabel = appLabel,
                category = category,
                perAppDailyCapSeconds = capSec
            )
        }
    }

    fun removeRestrictedApp(packageName: String) {
        viewModelScope.launch {
            enforcementRepository.removeRestrictedApp(packageName)
        }
    }

    fun toggleStudyWhitelist(app: InstalledAppInfo) {
        viewModelScope.launch {
            if (app.packageName in uiState.value.studyWhitelistPackages) {
                enforcementRepository.removeFromStudyWhitelist(app.packageName)
            } else {
                enforcementRepository.addToStudyWhitelist(app.packageName, app.label)
            }
        }
    }

    fun toggleTheme() {
        val isDark = preferencesRepository.config.value.isDarkTheme
        preferencesRepository.setDarkTheme(!isDark)
    }

    fun toggleSleepRoutineDoneToday() {
        val current = uiState.value.dashboard?.sleepRoutineDoneToday == true
        viewModelScope.launch {
            progressRepository.setSleepRoutineDoneToday(!current)
        }
    }

    fun togglePriorityTaskCompleted(taskId: Long) {
        val target = uiState.value.dashboard?.todayPriorities?.firstOrNull { it.id == taskId }
        viewModelScope.launch {
            productivityRepository.toggleTaskCompleted(taskId)
            if (target != null && !target.isCompleted) {
                animationController.triggerTaskComplete(
                    taskTitle = target.title,
                    rewardLabel = "+30 XP"
                )
            }
        }
    }

    fun saveQuickTask(
        title: String,
        notes: String,
        category: String,
        priority: TaskPriority,
        deadlineDate: String?
    ) {
        viewModelScope.launch {
            productivityRepository.saveTask(
                title = title,
                notes = notes,
                category = category,
                priority = priority,
                deadlineDate = deadlineDate
            )
        }
    }

    fun saveTodayReflection(content: String) {
        viewModelScope.launch {
            progressRepository.saveTodayReflection(content)
        }
    }

    fun startQuickRestTimer() {
        val defaultSeconds = restTimerController.state.value.defaultRestSeconds
        restTimerController.start(defaultSeconds, nextExerciseName = null)
    }

    fun skipQuickRestTimer() {
        restTimerController.skip()
    }

    fun updateNotificationPreferences(prefs: NotificationPreferences) {
        viewModelScope.launch {
            progressRepository.updateNotificationPreferences(prefs)
        }
    }

    private data class EnforcementUiBundle(
        val restricted: List<RestrictedApp>,
        val study: List<StudyWhitelistApp>,
        val usageRows: List<AppUsageDaily>,
        val todayOverrides: List<ManualOverrideRecord>,
        val recentOverrides: List<ManualOverrideRecord>
    )

    private data class UiFilterBundle(
        val tab: HomeSubTab,
        val appFilter: AppListFilter,
        val query: String,
        val loading: Boolean,
        val weeklyUsage: Boolean
    )
}
