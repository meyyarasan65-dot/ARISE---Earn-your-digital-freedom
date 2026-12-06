package com.arise.app.ui.more

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arise.app.BuildConfig
import com.arise.app.R
import com.arise.app.domain.model.InstalledAppInfo
import com.arise.app.domain.model.NotificationPreferences
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.ui.components.AppIconImage
import com.arise.app.ui.components.AriseIconActionButton
import com.arise.app.ui.focus.FocusRatesDialog
import com.arise.app.ui.home.NotificationSettingsDialog
import com.arise.app.ui.navigation.AriseTab
import com.arise.app.ui.theme.AriseTheme
import com.arise.app.ui.theme.StatusDanger
import com.arise.app.ui.theme.StatusHealthy
import com.arise.app.ui.wallet.ConversionRatesDialog
import com.arise.app.ui.wallet.WalletRulesDialog

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreScreen(
    onOpenPermissions: () -> Unit,
    onNavigateToTab: (AriseTab) -> Unit,
    onOpenJournal: () -> Unit = {},
    onOpenSleepRoutine: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenAnimationGallery: () -> Unit = {},
    viewModel: MoreViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showExerciseRatesDialog by remember { mutableStateOf(false) }
    var showWalletRulesDialog by remember { mutableStateOf(false) }
    var showFocusRatesDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showRestrictedAppsDialog by remember { mutableStateOf(false) }
    var showWhitelistDialog by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("MORE & SAFETY NET", style = MaterialTheme.typography.labelSmall)
                Text("Settings, Backup & Data", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "100% offline local configuration, JSON backup & restore, and data controls.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            val colors = AriseTheme.colors
            SettingsCard(title = "JOURNAL, HABITS, GOALS & ANALYTICS") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AriseIconActionButton(
                        label = "Reflections",
                        iconRes = R.drawable.ic_journal,
                        filled = true,
                        accentColor = colors.xpViolet,
                        onClick = onOpenJournal
                    )
                    AriseIconActionButton(
                        label = "Sleep routine",
                        iconRes = R.drawable.ic_sleep,
                        accentColor = colors.xpViolet,
                        onClick = onOpenSleepRoutine
                    )
                    AriseIconActionButton(
                        label = "Goals",
                        iconRes = R.drawable.ic_goals,
                        accentColor = colors.xpViolet,
                        onClick = onOpenGoals
                    )
                    AriseIconActionButton(
                        label = "Analytics",
                        iconRes = R.drawable.ic_analytics,
                        accentColor = colors.focusBlue,
                        onClick = onOpenAnalytics
                    )
                }
            }
        }

        if (state.isBusy || state.feedbackMessage != null) {
            item {
                val borderColor = when {
                    state.isBusy -> MaterialTheme.colorScheme.outline
                    state.feedbackIsError -> StatusDanger
                    else -> StatusHealthy
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text("Working...", style = MaterialTheme.typography.bodyMedium)
                            } else {
                                Text(
                                    text = state.feedbackMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (state.feedbackIsError) StatusDanger else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (!state.isBusy && state.feedbackMessage != null) {
                            TextButton(onClick = viewModel::clearFeedback) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsCard(title = "APPEARANCE & BLOCKER ENGINE") {
                SettingToggleRow(
                    title = "Dark theme",
                    subtitle = if (state.blockerConfig.isDarkTheme) "OLED dark palette active" else "High-contrast light palette active",
                    checked = state.blockerConfig.isDarkTheme,
                    onCheckedChange = viewModel::setDarkTheme
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("Foreground app polling interval", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "Current: ${state.blockerConfig.pollingIntervalSeconds}s (lower = faster block response; higher = lower battery)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(2, 3, 5, 8).forEach { seconds ->
                        FilterChip(
                            selected = state.blockerConfig.pollingIntervalSeconds == seconds,
                            onClick = { viewModel.setPollingIntervalSeconds(seconds) },
                            label = { Text(if (seconds == 3) "3s (Default)" else "${seconds}s") }
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenPermissions,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Review Android permissions & setup")
                }
            }
        }

        item {
            SettingsCard(title = "WORKOUT DEFAULTS & CONVERSION RATES") {
                Text(
                    text = "Default rest timer: ${state.restTimerState.defaultRestSeconds}s",
                    style = MaterialTheme.typography.bodyLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(30, 60, 90, 120).forEach { sec ->
                        FilterChip(
                            selected = state.restTimerState.defaultRestSeconds == sec,
                            onClick = { viewModel.setDefaultRestSeconds(sec) },
                            label = { Text("${sec}s") }
                        )
                    }
                }
                SettingToggleRow(
                    title = "Auto-start rest timer",
                    subtitle = "Automatically begin rest countdown when a set is logged",
                    checked = state.restTimerState.autoStartAfterSet,
                    onCheckedChange = viewModel::setAutoStartRestAfterSet
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    text = "${state.exercises.size} exercises configured for workout credit rates.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AriseIconActionButton(
                        label = "Exercise rates",
                        iconRes = R.drawable.ic_nav_train,
                        filled = true,
                        enabled = state.exercises.isNotEmpty(),
                        onClick = { showExerciseRatesDialog = true }
                    )
                    if (state.exercises.isEmpty()) {
                        AriseIconActionButton(
                            label = "Load starters",
                            onClick = viewModel::restoreStarterExercises
                        )
                    }
                }
            }
        }

        item {
            SettingsCard(title = "CAPS, EXPIRATION & FOCUS RATES") {
                val settings = state.walletSettings
                Text(
                    text = "Mode: ${settings.expirationMode.displayName}" +
                        if (settings.expirationMode.name == "CAPPED_CARRY_OVER") {
                            " (max ${settings.maxCarryOverSeconds / 60}m)"
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "Caps: Workout ${settings.dailyWorkoutCapSeconds / 60}m • Focus ${settings.dailyFocusCapSeconds / 60}m • Entertainment ${settings.dailyEntertainmentCapSeconds / 60}m • Per-app ${
                        if (settings.perAppDailyCapSeconds > 0) "${settings.perAppDailyCapSeconds / 60}m" else "Off"
                    } • Overrides ${settings.dailyOverrideLimit}/day",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Focus rewards: 25m -> ${settings.focusReward25MinSeconds / 60}m • 45m -> ${settings.focusReward45MinSeconds / 60}m • 50m -> ${settings.focusReward50MinSeconds / 60}m • 90m -> ${settings.focusReward90MinSeconds / 60}m • Custom ${settings.focusCustomRewardPerMinuteSeconds}s/min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AriseIconActionButton(
                        label = "Caps & expiry",
                        iconRes = R.drawable.ic_nav_wallet,
                        filled = true,
                        onClick = { showWalletRulesDialog = true }
                    )
                    AriseIconActionButton(
                        label = "Focus rates",
                        iconRes = R.drawable.ic_nav_focus,
                        accentColor = AriseTheme.colors.focusBlue,
                        onClick = { showFocusRatesDialog = true }
                    )
                }
            }
        }

        item {
            SettingsCard(title = "RESTRICTED APPS & WHITELISTS") {
                Text(
                    text = "${state.restrictedApps.size} restricted apps • ${state.studyWhitelistApps.size} study-whitelisted apps",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "Essential system apps (dialer, SMS, launcher, Settings, Android System, and ARISE) are always protected and cannot be locked.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AriseIconActionButton(
                        label = "Restricted apps",
                        iconRes = R.drawable.ic_shield,
                        filled = true,
                        onClick = {
                            viewModel.refreshInstalledApps()
                            showRestrictedAppsDialog = true
                        }
                    )
                    AriseIconActionButton(
                        label = "Study whitelist",
                        iconRes = R.drawable.ic_study,
                        accentColor = AriseTheme.colors.focusBlue,
                        onClick = {
                            viewModel.refreshInstalledApps()
                            showWhitelistDialog = true
                        }
                    )
                }
                TextButton(onClick = { onNavigateToTab(AriseTab.HOME) }) {
                    Text("Manage per-app categories & caps on Home -> Apps")
                }
            }
        }

        item {
            val activeCount = countEnabledNotifications(state.notificationPreferences)
            SettingsCard(title = "LOCAL NOTIFICATIONS (9 TOGGLES)") {
                Text(
                    text = "$activeCount of 9 local notification rules enabled",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "Workout, Rest-timer end, Focus complete, Study check-in, 90%/0% allowance alerts, Pending priority deadline, Bedtime, Wake-up, and Daily reflection.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { showNotificationsDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Configure all 9 notifications")
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("BACKUP, RESTORE & DATA RESET", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "Current wallet ledger balance: ${CreditFormatters.formatSeconds(state.balanceSeconds)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Exports all workouts, routines, focus sessions, tasks, append-only credit ledger, settings, restricted apps, whitelists, reflections, and preferences to ${viewModel.suggestedBackupFileName()}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AriseIconActionButton(
                            label = "Export JSON",
                            filled = true,
                            enabled = !state.isBusy,
                            onClick = { exportLauncher.launch(viewModel.suggestedBackupFileName()) }
                        )
                        AriseIconActionButton(
                            label = "Import JSON",
                            enabled = !state.isBusy,
                            onClick = {
                                importLauncher.launch(
                                    arrayOf("application/json", "text/plain", "*/*")
                                )
                            }
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = "Permanently wipe all personal logs, workouts, focus history, credit ledger, settings, and cancel every scheduled alarm.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showDeleteConfirmDialog = true },
                        enabled = !state.isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                        border = BorderStroke(1.dp, StatusDanger),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete all personal data")
                    }
                }
            }
        }

        if (BuildConfig.DEBUG) {
            item {
                SettingsCard(title = "DEVELOPER MOTION TOOLS") {
                    Text(
                        text = "Inspect and test every event-driven animation in isolation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AriseIconActionButton(
                        label = "Animation Gallery",
                        iconRes = R.drawable.ic_trophy,
                        accentColor = AriseTheme.colors.xpViolet,
                        onClick = onOpenAnimationGallery
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showExerciseRatesDialog) {
        ConversionRatesDialog(
            exercises = state.exercises,
            onDismiss = { showExerciseRatesDialog = false },
            onUpdateRate = viewModel::updateExerciseRate
        )
    }

    if (showWalletRulesDialog) {
        WalletRulesDialog(
            initial = state.walletSettings,
            onDismiss = { showWalletRulesDialog = false },
            onSave = { updated ->
                viewModel.updateWalletSettings(updated)
                showWalletRulesDialog = false
            }
        )
    }

    if (showFocusRatesDialog) {
        FocusRatesDialog(
            settings = state.walletSettings,
            onDismiss = { showFocusRatesDialog = false },
            onSave = viewModel::updateFocusRates
        )
    }

    if (showNotificationsDialog) {
        NotificationSettingsDialog(
            initial = state.notificationPreferences,
            onDismiss = { showNotificationsDialog = false },
            onSave = { prefs ->
                viewModel.updateNotificationPreferences(prefs)
                showNotificationsDialog = false
            }
        )
    }

    if (showRestrictedAppsDialog) {
        AppSelectionDialog(
            title = "Restricted apps",
            subtitle = "Selected apps spend time credits and lock at 0 balance. Study-whitelisted apps are removed from restrictions automatically.",
            apps = state.installedApps,
            selectedPackages = state.restrictedApps.map { it.packageName }.toSet(),
            onToggleApp = viewModel::toggleRestrictedApp,
            onDismiss = { showRestrictedAppsDialog = false }
        )
    }

    if (showWhitelistDialog) {
        AppSelectionDialog(
            title = "Study-mode whitelist",
            subtitle = "Allowed during Study Mode. Essential system apps are always whitelisted automatically.",
            apps = state.installedApps,
            selectedPackages = state.studyWhitelistApps.map { it.packageName }.toSet(),
            onToggleApp = viewModel::toggleStudyWhitelist,
            onDismiss = { showWhitelistDialog = false }
        )
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text("Restore from JSON backup?") },
            text = {
                Text(
                    "This replaces all current local tables, append-only ledger history, balance, and preferences with the selected ARISE backup file. Verify fails safely if the file is invalid or tampered."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.importBackupFromUri(uri)
                        pendingImportUri = null
                    }
                ) {
                    Text("Restore now")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteConfirmDialog) {
        DeleteAllDataConfirmationDialog(
            onDismiss = { showDeleteConfirmDialog = false },
            onConfirmDelete = {
                viewModel.deleteAllPersonalData()
                showDeleteConfirmDialog = false
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall)
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AppSelectionDialog(
    title: String,
    subtitle: String,
    apps: List<InstalledAppInfo>,
    selectedPackages: Set<String>,
    onToggleApp: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) {
            apps
        } else {
            apps.filter {
                it.label.lowercase().contains(needle) ||
                    it.packageName.lowercase().contains(needle)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Filter apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val isChecked = app.packageName in selectedPackages
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !app.isEssential) {
                                    onToggleApp(app)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AppIconImage(
                                        packageName = app.packageName,
                                        appLabel = app.label,
                                        size = 28.dp
                                    )
                                    Column {
                                        Text(app.label, style = MaterialTheme.typography.bodyLarge)
                                        if (app.isEssential) {
                                            Text(
                                                text = "Essential system app (always allowed)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Checkbox(
                                    checked = isChecked || app.isEssential,
                                    enabled = !app.isEssential,
                                    onCheckedChange = {
                                        if (!app.isEssential) {
                                            onToggleApp(app)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun DeleteAllDataConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    var confirmText by remember { mutableStateOf("") }
    val canDelete = confirmText.trim().equals("DELETE", ignoreCase = false)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete all personal data?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This permanently erases all exercises, routines, workouts, PRs, focus sessions, tasks, credit ledger entries, usage logs, overrides, rest days, sleep logs, reflections, notification settings, preferences, and cancels scheduled alarms.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Export a JSON backup first if you may want to restore later. Type DELETE below to confirm.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusDanger
                )
                OutlinedTextField(
                    value = confirmText,
                    onValueChange = { confirmText = it },
                    label = { Text("Type DELETE") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = canDelete,
                colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
            ) {
                Text("Erase everything")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun countEnabledNotifications(prefs: NotificationPreferences): Int =
    listOf(
        prefs.workoutReminderEnabled,
        prefs.restTimerEndEnabled,
        prefs.focusCompleteEnabled,
        prefs.studyReminderEnabled,
        prefs.allowanceWarningsEnabled,
        prefs.pendingPriorityDeadlineEnabled,
        prefs.bedtimeReminderEnabled,
        prefs.wakeUpReminderEnabled,
        prefs.dailyReflectionEnabled
    ).count { it }
