package com.arise.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arise.app.R
import com.arise.app.core.time.MonotonicClock
import com.arise.app.domain.model.InstalledAppInfo
import com.arise.app.domain.model.RestrictedApp
import com.arise.app.domain.model.RestrictedAppCategory
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.ui.components.AppIconImage
import com.arise.app.ui.focus.TaskEditorDialog
import com.arise.app.ui.navigation.AriseTab
import com.arise.app.ui.theme.AriseTheme
import com.arise.app.ui.theme.StatusDanger
import com.arise.app.ui.theme.StatusHealthy
import com.arise.app.ui.theme.StatusWarning
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    onOpenPermissions: () -> Unit,
    onNavigateToTab: (AriseTab) -> Unit = {},
    onOpenJournal: () -> Unit = {},
    onOpenSleepRoutine: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    var showOemTips by remember { mutableStateOf(false) }
    var editingAppTarget by remember { mutableStateOf<Pair<InstalledAppInfo, RestrictedApp?>?>(null) }
    var showQuickTaskDialog by remember { mutableStateOf(false) }
    var showReflectionDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.arise_logo_mark),
                    contentDescription = "ARISE logo",
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Column {
                    Text(
                        text = "ARISE",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AriseTheme.colors.workoutLime,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "EARN YOUR DIGITAL FREEDOM",
                        style = MaterialTheme.typography.labelSmall,
                        color = AriseTheme.colors.secondaryGrey,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = { showNotificationsDialog = true }) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_alerts),
                        contentDescription = "Notification alerts",
                        tint = AriseTheme.colors.xpViolet,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = viewModel::toggleTheme) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_theme),
                        contentDescription = if (state.config.isDarkTheme) "Switch to light theme" else "Switch to dark theme",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onOpenPermissions) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_shield),
                        contentDescription = "Permissions and setup",
                        tint = AriseTheme.colors.focusBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        PrimaryTabRow(selectedTabIndex = state.selectedSubTab.ordinal) {
            HomeSubTab.entries.forEach { tab ->
                Tab(
                    selected = state.selectedSubTab == tab,
                    onClick = { viewModel.selectSubTab(tab) },
                    text = { Text(tab.label, maxLines = 1, softWrap = false) }
                )
            }
        }

        when (state.selectedSubTab) {
            HomeSubTab.OVERVIEW -> HomeOverviewTab(
                state = state,
                clock = viewModel.clock,
                showOemTips = showOemTips,
                onToggleOemTips = { showOemTips = !showOemTips },
                onRestartService = viewModel::restartService,
                onOpenPermissions = onOpenPermissions,
                onToggleEnforcement = viewModel::toggleEnforcement,
                onSetPollingInterval = viewModel::setPollingIntervalSeconds,
                onOpenAppsTab = { viewModel.selectSubTab(HomeSubTab.APPS) },
                onToggleSleepDone = viewModel::toggleSleepRoutineDoneToday,
                onTogglePriorityDone = viewModel::togglePriorityTaskCompleted,
                onStartWorkout = { onNavigateToTab(AriseTab.TRAIN) },
                onStartFocus = { onNavigateToTab(AriseTab.FOCUS) },
                onAddTask = { showQuickTaskDialog = true },
                onOpenWallet = { onNavigateToTab(AriseTab.WALLET) },
                onStartRestTimer = viewModel::startQuickRestTimer,
                onSkipRestTimer = viewModel::skipQuickRestTimer,
                onWriteReflection = { showReflectionDialog = true },
                onOpenJournal = onOpenJournal,
                onOpenSleepRoutine = onOpenSleepRoutine,
                onOpenGoals = onOpenGoals,
                onOpenAnalytics = onOpenAnalytics,
                onOpenAppInfo = {
                    context.startActivity(viewModel.permissionHelper.appDetailsSettingsIntent())
                }
            )
            HomeSubTab.APPS -> HomeAppsTab(
                state = state,
                onSelectFilter = viewModel::selectAppFilter,
                onUpdateSearch = viewModel::updateSearchQuery,
                onEditRestricted = { app, existing ->
                    editingAppTarget = app to existing
                },
                onToggleStudy = viewModel::toggleStudyWhitelist
            )
            HomeSubTab.USAGE -> HomeUsageTab(
                state = state,
                onSetWeekly = viewModel::setWeeklyUsageMode
            )
        }
    }

    editingAppTarget?.let { (app, existing) ->
        RestrictedAppConfigDialog(
            app = app,
            existing = existing,
            onDismiss = { editingAppTarget = null },
            onSave = { category, perAppCapMinutes ->
                viewModel.saveRestrictedApp(
                    packageName = app.packageName,
                    appLabel = app.label,
                    category = category,
                    perAppCapMinutes = perAppCapMinutes
                )
                editingAppTarget = null
            },
            onUnrestrict = if (existing != null) {
                {
                    viewModel.removeRestrictedApp(app.packageName)
                    editingAppTarget = null
                }
            } else {
                null
            }
        )
    }

    if (showQuickTaskDialog) {
        TaskEditorDialog(
            initial = null,
            onDismiss = { showQuickTaskDialog = false },
            onSave = { _, title, notes, category, priority, deadline ->
                viewModel.saveQuickTask(title, notes, category, priority, deadline)
            }
        )
    }

    if (showReflectionDialog) {
        ReflectionDialog(
            initialContent = state.dashboard?.todayReflection.orEmpty(),
            onDismiss = { showReflectionDialog = false },
            onSave = viewModel::saveTodayReflection
        )
    }

    if (showNotificationsDialog) {
        NotificationSettingsDialog(
            initial = state.notificationPreferences,
            onDismiss = { showNotificationsDialog = false },
            onSave = viewModel::updateNotificationPreferences
        )
    }
}

@Composable
private fun HomeOverviewTab(
    state: HomeUiState,
    clock: MonotonicClock,
    showOemTips: Boolean,
    onToggleOemTips: () -> Unit,
    onRestartService: () -> Unit,
    onOpenPermissions: () -> Unit,
    onToggleEnforcement: () -> Unit,
    onSetPollingInterval: (Int) -> Unit,
    onOpenAppsTab: () -> Unit,
    onToggleSleepDone: () -> Unit,
    onTogglePriorityDone: (Long) -> Unit,
    onStartWorkout: () -> Unit,
    onStartFocus: () -> Unit,
    onAddTask: () -> Unit,
    onOpenWallet: () -> Unit,
    onStartRestTimer: () -> Unit,
    onSkipRestTimer: () -> Unit,
    onWriteReflection: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenSleepRoutine: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    val intervalOptions = listOf(2, 3, 5, 8, 10)
    val dashboard = state.dashboard

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (dashboard != null) {
            item {
                DashboardHeaderAndLevelCard(dashboard = dashboard)
            }
            item {
                DailyScoreAndStatsCard(
                    dashboard = dashboard,
                    balanceSeconds = state.balanceSeconds,
                    onToggleSleepDone = onToggleSleepDone
                )
            }
            item {
                MissionsAndPrioritiesCard(
                    dashboard = dashboard,
                    onTogglePriorityDone = onTogglePriorityDone
                )
            }
        }

        item {
            QuickActionsCard(
                restTimerState = state.restTimerState,
                clock = clock,
                onStartWorkout = onStartWorkout,
                onStartFocus = onStartFocus,
                onAddTask = onAddTask,
                onOpenWallet = onOpenWallet,
                onStartRestTimer = onStartRestTimer,
                onSkipRestTimer = onSkipRestTimer,
                onWriteReflection = onWriteReflection,
                onOpenJournal = onOpenJournal,
                onOpenSleepRoutine = onOpenSleepRoutine,
                onOpenGoals = onOpenGoals,
                onOpenAnalytics = onOpenAnalytics
            )
        }

        item {
            AllowanceAndAppCapsCard(
                spentTodaySeconds = state.spentTodaySeconds,
                dailyEntertainmentCapSeconds = state.walletSettings.dailyEntertainmentCapSeconds,
                globalPerAppCapSeconds = state.walletSettings.perAppDailyCapSeconds,
                restrictedApps = state.restrictedApps.values,
                todayUsageByPkg = state.todayAppUsageSecondsByPkg,
                overridesUsed = state.todayOverrides.size,
                overrideLimit = state.walletSettings.dailyOverrideLimit
            )
        }

        item {
            ServiceHealthCard(
                state = state,
                showOemTips = showOemTips,
                onToggleOemTips = onToggleOemTips,
                onRestartService = onRestartService,
                onOpenAppInfo = onOpenAppInfo
            )
        }

        item {
            val primaryText = when {
                !state.permissions.coreBlockingReady -> "Complete permission setup"
                state.config.isEnabled -> "Pause enforcement"
                else -> "Start enforcement"
            }
            Button(
                onClick = {
                    if (!state.permissions.coreBlockingReady) {
                        onOpenPermissions()
                    } else {
                        onToggleEnforcement()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = primaryText,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Restricted apps (${state.restrictedApps.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${state.studyWhitelistPackages.size} study app(s) whitelisted",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onOpenAppsTab, shape = RoundedCornerShape(8.dp)) {
                        Text("Manage")
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Polling interval (screen on only)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Polling stops automatically when the screen turns off and reconciles when it turns back on.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        intervalOptions.forEach { seconds ->
                            FilterChip(
                                selected = state.config.pollingIntervalSeconds == seconds,
                                onClick = { onSetPollingInterval(seconds) },
                                label = { Text("${seconds}s") }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeAppsTab(
    state: HomeUiState,
    onSelectFilter: (AppListFilter) -> Unit,
    onUpdateSearch: (String) -> Unit,
    onEditRestricted: (InstalledAppInfo, RestrictedApp?) -> Unit,
    onToggleStudy: (InstalledAppInfo) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppListFilter.entries.forEach { filter ->
                    val countSuffix = when (filter) {
                        AppListFilter.ALL -> ""
                        AppListFilter.RESTRICTED -> " (${state.restrictedApps.size})"
                        AppListFilter.STUDY -> " (${state.studyWhitelistPackages.size})"
                    }
                    FilterChip(
                        selected = state.appFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text("${filter.label}$countSuffix") }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onUpdateSearch,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search installed apps") }
            )
        }

        if (state.isLoadingApps) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        } else {
            items(state.installedApps, key = { it.packageName }) { app ->
                val restricted = state.restrictedApps[app.packageName]
                val isStudy = app.packageName in state.studyWhitelistPackages

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (restricted != null) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !app.isEssential && !isStudy) {
                            onEditRestricted(app, restricted)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppIconImage(packageName = app.packageName, appLabel = app.label)

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = when {
                                app.isEssential -> "Essential • always allowed"
                                isStudy -> "Study whitelist • always allowed"
                                restricted != null -> {
                                    val cap = restricted.perAppDailyCapSeconds?.let { " • ${it / 60}m/day" } ?: ""
                                    "Restricted • ${restricted.category.displayName}$cap"
                                }
                                else -> app.packageName
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = when {
                                    isStudy -> AriseTheme.colors.focusBlue
                                    restricted != null -> AriseTheme.colors.warningRed
                                    else -> AriseTheme.colors.secondaryGrey
                                }
                            )
                        }

                        if (app.isEssential) {
                            Text(
                                text = "PROTECTED",
                                style = MaterialTheme.typography.labelSmall,
                                color = AriseTheme.colors.secondaryGrey,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = { onToggleStudy(app) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_study),
                                        contentDescription = if (isStudy) "Remove from study whitelist" else "Add to study whitelist",
                                        tint = if (isStudy) AriseTheme.colors.focusBlue else AriseTheme.colors.inactiveGrey,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (!isStudy) {
                                    OutlinedButton(
                                        onClick = { onEditRestricted(app, restricted) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (restricted != null) "Edit" else "Restrict",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeUsageTab(
    state: HomeUiState,
    onSetWeekly: (Boolean) -> Unit
) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("MMM d • h:mm a", Locale.US) }
    val zoneId = remember { ZoneId.systemDefault() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !state.weeklyUsageMode,
                    onClick = { onSetWeekly(false) },
                    label = { Text("Today") }
                )
                FilterChip(
                    selected = state.weeklyUsageMode,
                    onClick = { onSetWeekly(true) },
                    label = { Text("Last 7 days") }
                )
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    UsageStatColumn(
                        label = "TODAY",
                        value = CreditFormatters.formatSeconds(state.usageStats.todayTotalSeconds)
                    )
                    UsageStatColumn(
                        label = "7-DAY TOTAL",
                        value = CreditFormatters.formatSeconds(state.usageStats.weeklyTotalSeconds)
                    )
                    UsageStatColumn(
                        label = "DAILY AVG",
                        value = CreditFormatters.formatSeconds(state.usageStats.averageDailyScreenTimeSeconds)
                    )
                }
            }
        }

        item {
            Text(
                text = "Most-used apps",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (state.usageStats.mostUsedApps.isEmpty()) {
            item {
                Text(
                    text = "No foreground usage recorded yet. Keep enforcement running while using apps.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.usageStats.mostUsedApps, key = { it.packageName }) { app ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppIconImage(packageName = app.packageName, appLabel = app.appLabel)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appLabel, style = MaterialTheme.typography.bodyLarge)
                            val tag = if (app.isRestricted) "Restricted • " else ""
                            Text(
                                text = "${tag}${app.totalLaunches} launches",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (app.isRestricted) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = CreditFormatters.formatSeconds(app.totalForegroundSeconds),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Manual override log (${state.todayOverrides.size}/${state.walletSettings.dailyOverrideLimit} today)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (state.recentOverrides.isEmpty()) {
            item {
                Text(
                    text = "No manual overrides recorded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.recentOverrides, key = { it.id }) { item ->
                val timeStr = Instant.ofEpochMilli(item.grantedAtEpochMs)
                    .atZone(zoneId)
                    .format(timeFormatter)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(item.appLabel, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "${item.durationSeconds / 60}m • $timeStr",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Reason: ${item.reason}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageStatColumn(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestrictedAppConfigDialog(
    app: InstalledAppInfo,
    existing: RestrictedApp?,
    onDismiss: () -> Unit,
    onSave: (RestrictedAppCategory, Int?) -> Unit,
    onUnrestrict: (() -> Unit)?
) {
    var category by remember(app.packageName) {
        mutableStateOf(existing?.category ?: RestrictedAppCategory.OTHER)
    }
    var perAppCapMinText by remember(app.packageName) {
        mutableStateOf(existing?.perAppDailyCapSeconds?.let { (it / 60).toString() } ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Category", style = MaterialTheme.typography.labelSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RestrictedAppCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.displayName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = perAppCapMinText,
                    onValueChange = { perAppCapMinText = it.filter(Char::isDigit) },
                    label = { Text("Per-app daily cap (min, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val capMin = perAppCapMinText.toIntOrNull()?.takeIf { it > 0 }
                    onSave(category, capMin)
                }
            ) {
                Text(if (existing != null) "Save" else "Restrict")
            }
        },
        dismissButton = {
            Row {
                if (onUnrestrict != null) {
                    TextButton(onClick = onUnrestrict) {
                        Text("Unrestrict", color = StatusDanger)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun ServiceHealthCard(
    state: HomeUiState,
    showOemTips: Boolean,
    onToggleOemTips: () -> Unit,
    onRestartService: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    val health = state.serviceHealth
    val (statusLabel, statusColor) = when {
        health.startFailureReason != null -> "Restart required" to StatusDanger
        !state.permissions.coreBlockingReady -> "Permissions missing" to StatusWarning
        !state.config.isEnabled -> "Paused by you" to MaterialTheme.colorScheme.onSurfaceVariant
        !health.isRunning -> "Service stopped" to StatusDanger
        state.restrictedApps.isEmpty() -> "Running • idle (no apps restricted)" to StatusWarning
        !health.isScreenOn -> "Running • paused while screen off" to StatusHealthy
        health.isPollingActive -> "Running • active (${state.config.pollingIntervalSeconds}s)" to StatusHealthy
        else -> "Running" to StatusHealthy
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TextButton(onClick = onToggleOemTips) {
                    Text(if (showOemTips) "Hide tips" else "OEM tips")
                }
            }

            if (health.lastForegroundPackage != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Last foreground: ${health.lastForegroundPackage}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (health.startFailureReason != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Background start blocked: ${health.startFailureReason}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusDanger
                )
            }

            if (!state.permissions.batteryOptimizationIgnored) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Battery optimization is still active. Exempt ARISE in Permissions to prevent OEM kills.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusWarning
                )
            }

            if (state.config.isEnabled && !health.isRunning && state.permissions.coreBlockingReady) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRestartService,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Restart enforcement service")
                }
            }

            if (showOemTips) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "${state.oemGuidance.manufacturerLabel} survival steps",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                state.oemGuidance.steps.forEachIndexed { index, step ->
                    Text(
                        text = "${index + 1}. $step",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onOpenAppInfo) {
                    Text("Open ARISE app settings")
                }
            }
        }
    }
}
