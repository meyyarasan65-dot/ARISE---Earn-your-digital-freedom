package com.arise.app.ui.focus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arise.app.core.time.MonotonicClock
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.productivity.FocusRewardCalculator
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.ui.animation.productivity.FocusCircularTimerRing
import com.arise.app.ui.animation.productivity.FocusModeAnimation
import com.arise.app.ui.theme.AriseTheme
import com.arise.app.ui.theme.StatusDanger
import com.arise.app.ui.theme.StatusWarning
import com.arise.app.ui.theme.StatusDanger
import com.arise.app.ui.theme.StatusHealthy
import com.arise.app.ui.theme.StatusWarning
import com.arise.app.ui.train.formatDurationMmSs
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun FocusScreen(
    viewModel: FocusViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.reconcileIfExpired()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var editingTask by remember { mutableStateOf<FocusTask?>(null) }
    var showNewTaskDialog by remember { mutableStateOf(false) }
    var showRatesDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = state.selectedSubTab.ordinal) {
            FocusSubTab.entries.forEach { tab ->
                Tab(
                    selected = state.selectedSubTab == tab,
                    onClick = { viewModel.selectSubTab(tab) },
                    text = { Text(tab.label) }
                )
            }
        }

        when (state.selectedSubTab) {
            FocusSubTab.TIMER -> FocusTimerTab(
                state = state,
                viewModel = viewModel,
                onOpenRates = { showRatesDialog = true }
            )
            FocusSubTab.TASKS -> FocusTasksTab(
                state = state,
                onNewTask = { showNewTaskDialog = true },
                onEditTask = { editingTask = it },
                onToggleComplete = viewModel::toggleTaskCompleted,
                onTogglePriority = viewModel::toggleDailyPriority,
                onDismissLimitMsg = viewModel::clearPriorityLimitMessage
            )
            FocusSubTab.STATS -> FocusStatsTab(state = state)
        }
    }

    if (showNewTaskDialog || editingTask != null) {
        TaskEditorDialog(
            initial = editingTask,
            onDismiss = {
                showNewTaskDialog = false
                editingTask = null
            },
            onSave = viewModel::saveTask,
            onDelete = editingTask?.let { task -> { viewModel.deleteTask(task.id) } }
        )
    }

    if (showRatesDialog) {
        FocusRatesDialog(
            settings = state.walletSettings,
            onDismiss = { showRatesDialog = false },
            onSave = viewModel::updateFocusRates
        )
    }

    state.lastCompletedReward?.let { reward ->
        FocusRewardDialog(
            reward = reward,
            onDismiss = viewModel::dismissRewardDialog
        )
    }
}

@Composable
private fun FocusTimerTab(
    state: FocusUiState,
    viewModel: FocusViewModel,
    onOpenRates: () -> Unit
) {
    val presets = listOf(25, 45, 50, 90)
    var selectedMinutes by remember { mutableIntStateOf(25) }
    var isCustomSelected by remember { mutableStateOf(false) }
    var customMinutesText by remember { mutableStateOf("30") }
    var subjectTag by remember { mutableStateOf("") }
    var selectedTask by remember { mutableStateOf<FocusTask?>(null) }
    var isStudyMode by remember { mutableStateOf(false) }
    var customStudyBlocked by remember { mutableStateOf<Set<String>?>(null) }
    var showStudyAppsDialog by remember { mutableStateOf(false) }
    var showTaskPickerDialog by remember { mutableStateOf(false) }
    var showInterruptConfirm by remember { mutableStateOf(false) }
    var showFocusActivation by remember { mutableStateOf(false) }
    var activationMinutes by remember { mutableIntStateOf(25) }
    var activationStudyMode by remember { mutableStateOf(false) }

    val activeBlockedSet = customStudyBlocked ?: state.restrictedPackageDefaults

    val running = state.runningSession

    val effectiveMinutes = if (isCustomSelected) {
        (customMinutesText.toIntOrNull() ?: 30).coerceIn(1, 240)
    } else {
        selectedMinutes
    }
    val previewRewardSec = FocusRewardCalculator.rawRewardForDurationSeconds(
        targetDurationSeconds = effectiveMinutes * 60,
        settings = state.walletSettings
    )

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item {
            DailyMissionsCard(
                missions = state.missions,
                onToggleRestDay = viewModel::toggleRestDayToday
            )
        }

        if (running != null) {
            item {
                RunningFocusSessionCard(
                    running = running,
                    clock = viewModel.clock,
                    onExpired = viewModel::reconcileIfExpired,
                    onRequestInterrupt = { showInterruptConfirm = true }
                )
            }
        } else {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Focus timer",
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = onOpenRates) {
                                Text("Rates")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { mins ->
                                FilterChip(
                                    selected = !isCustomSelected && selectedMinutes == mins,
                                    onClick = {
                                        isCustomSelected = false
                                        selectedMinutes = mins
                                    },
                                    label = { Text("${mins}m") }
                                )
                            }
                            FilterChip(
                                selected = isCustomSelected,
                                onClick = { isCustomSelected = true },
                                label = { Text("Custom") }
                            )
                        }

                        if (isCustomSelected) {
                            OutlinedTextField(
                                value = customMinutesText,
                                onValueChange = { customMinutesText = it.filter(Char::isDigit) },
                                label = { Text("Custom minutes (1–240)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Text(
                            text = "Completion reward: +${CreditFormatters.formatSeconds(previewRewardSec)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AriseTheme.colors.focusBlue
                        )

                        OutlinedTextField(
                            value = subjectTag,
                            onValueChange = { subjectTag = it },
                            label = { Text("Subject tag (optional, e.g. DSA, AI, College)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("DSA", "AI", "College", "Reading").forEach { tag ->
                                FilterChip(
                                    selected = subjectTag.equals(tag, ignoreCase = true),
                                    onClick = { subjectTag = tag },
                                    label = { Text(tag) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Linked task",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = selectedTask?.title ?: "None selected",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            Row {
                                if (selectedTask != null) {
                                    TextButton(onClick = { selectedTask = null }) { Text("Clear") }
                                }
                                TextButton(onClick = { showTaskPickerDialog = true }) {
                                    Text("Pick task")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Study mode", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = "Temporarily block selected apps during this session",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isStudyMode,
                                onCheckedChange = { isStudyMode = it }
                            )
                        }

                        if (isStudyMode) {
                            OutlinedButton(
                                onClick = { showStudyAppsDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Apps to block (${activeBlockedSet.size} selected)")
                            }
                        }

                        Button(
                            onClick = {
                                activationMinutes = effectiveMinutes
                                activationStudyMode = isStudyMode
                                showFocusActivation = true
                                viewModel.startFocus(
                                    durationMinutes = effectiveMinutes,
                                    linkedTask = selectedTask,
                                    subjectTag = subjectTag,
                                    isStudyMode = isStudyMode,
                                    studyBlockedPackages = activeBlockedSet
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AriseTheme.colors.focusBlue,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        ) {
                            Text(
                                text = if (isStudyMode) "Start study mode (${effectiveMinutes}m)"
                                else "Start focus (${effectiveMinutes}m)",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showInterruptConfirm) {
        AlertDialog(
            onDismissRequest = { showInterruptConfirm = false },
            title = { Text("End focus session early?") },
            text = { Text("Interrupted sessions earn 0 credits and end Study mode.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showInterruptConfirm = false
                        viewModel.interruptFocus()
                    }
                ) {
                    Text("End session", color = StatusDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showInterruptConfirm = false }) { Text("Keep going") }
            }
        )
    }

    if (showStudyAppsDialog) {
        StudyModeAppsPickerDialog(
            apps = state.installableApps,
            studyWhitelistPackages = state.studyWhitelistPackages,
            initialSelected = activeBlockedSet,
            onDismiss = { showStudyAppsDialog = false },
            onConfirm = { picked ->
                customStudyBlocked = picked
                showStudyAppsDialog = false
            }
        )
    }

    if (showTaskPickerDialog) {
        val incomplete = state.tasks.filter { !it.isCompleted }
        AlertDialog(
            onDismissRequest = { showTaskPickerDialog = false },
            title = { Text("Link a task") },
            text = {
                if (incomplete.isEmpty()) {
                    Text("No active tasks yet. Create one in the Tasks tab.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(incomplete, key = { it.id }) { task ->
                            OutlinedButton(
                                onClick = {
                                    selectedTask = task
                                    if (subjectTag.isBlank()) subjectTag = task.category
                                    showTaskPickerDialog = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(task.title)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTaskPickerDialog = false }) { Text("Close") }
            }
        )
    }

        FocusModeAnimation(
            durationMinutes = activationMinutes,
            isStudyMode = activationStudyMode,
            visible = showFocusActivation,
            onFinished = { showFocusActivation = false }
        )
    }
}

@Composable
private fun DailyMissionsCard(
    missions: com.arise.app.domain.model.DailyMissionsStatus,
    onToggleRestDay: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daily missions (${missions.completedMissionsCount}/3)",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onToggleRestDay) {
                    Text(if (missions.isRestDayToday) "Rest day ON" else "Mark rest day")
                }
            }
            MissionRow(
                label = if (missions.isRestDayToday) "Today's workout (rest day)" else "Finish today's workout",
                done = missions.workoutOrRestDone
            )
            MissionRow(
                label = "Complete one focus session",
                done = missions.focusSessionDone
            )
            MissionRow(
                label = "Finish 3 daily priorities (${missions.prioritiesCompletedCount}/${missions.prioritiesSelectedCount.coerceAtLeast(3)})",
                done = missions.threePrioritiesDone
            )
        }
    }
}

@Composable
private fun MissionRow(label: String, done: Boolean) {
    val colors = AriseTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (done) MaterialTheme.colorScheme.onSurface else colors.secondaryGrey,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Text(
            text = if (done) "DONE" else "OPEN",
            style = MaterialTheme.typography.labelSmall,
            color = if (done) colors.workoutLime else colors.secondaryGrey,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun FocusTasksTab(
    state: FocusUiState,
    onNewTask: () -> Unit,
    onEditTask: (FocusTask) -> Unit,
    onToggleComplete: (Long) -> Unit,
    onTogglePriority: (Long) -> Unit,
    onDismissLimitMsg: () -> Unit
) {
    val todayPriorities = remember(state.tasks, state.todayDateStr) {
        state.tasks.filter { it.priorityForDate == state.todayDateStr }
    }
    var showCompleted by remember { mutableStateOf(false) }
    val visibleTasks = remember(state.tasks, showCompleted) {
        state.tasks.filter { if (showCompleted) true else !it.isCompleted }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = onNewTask,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Add task")
            }
        }

        state.priorityLimitMessage?.let { msg ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusWarning),
                    modifier = Modifier.clickable { onDismissLimitMsg() }
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusWarning,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Today's 3 priorities (${todayPriorities.size}/3 picked • ${todayPriorities.count { it.isCompleted }} done)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (todayPriorities.isEmpty()) {
                        Text(
                            text = "Tap 'Pin' on up to 3 tasks below to lock in today's priorities.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        todayPriorities.forEach { task ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Checkbox(
                                        checked = task.isCompleted,
                                        onCheckedChange = { onToggleComplete(task.id) }
                                    )
                                    Text(task.title, style = MaterialTheme.typography.bodyLarge)
                                }
                                TextButton(onClick = { onTogglePriority(task.id) }) {
                                    Text("Unpin")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tasks (${visibleTasks.size})", style = MaterialTheme.typography.titleMedium)
                FilterChip(
                    selected = showCompleted,
                    onClick = { showCompleted = !showCompleted },
                    label = { Text(if (showCompleted) "Showing all" else "Active only") }
                )
            }
        }

        items(visibleTasks, key = { it.id }) { task ->
            val isPinnedToday = task.priorityForDate == state.todayDateStr
            val isOverdue = !task.isCompleted &&
                !task.deadlineDate.isNullOrBlank() &&
                task.deadlineDate < state.todayDateStr

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isPinnedToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditTask(task) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = task.isCompleted,
                        onCheckedChange = { onToggleComplete(task.id) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.bodyLarge)
                        val deadlineTxt = task.deadlineDate?.let { " • Due $it" } ?: ""
                        Text(
                            text = "${task.category} • ${task.priority.displayName}$deadlineTxt",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isOverdue) StatusDanger else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { onTogglePriority(task.id) }) {
                        Text(if (isPinnedToday) "Pinned" else "Pin")
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusStatsTab(state: FocusUiState) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("MMM d • h:mm a", Locale.US) }
    val zoneId = remember { ZoneId.systemDefault() }
    val stats = state.stats

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatCell("TOTAL", formatHoursMinutes(stats.totalFocusSeconds))
                        StatCell("TODAY", formatHoursMinutes(stats.todayFocusSeconds))
                        StatCell("7 DAYS", formatHoursMinutes(stats.weeklyFocusSeconds))
                    }
                    Text(
                        text = if (stats.bestDayDate != null) {
                            "Best day: ${stats.bestDayDate} (${formatHoursMinutes(stats.bestDaySeconds)})"
                        } else {
                            "Best day: no completed sessions yet"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (stats.subjectStats.isNotEmpty()) {
            item {
                Text("Time by subject", style = MaterialTheme.typography.titleMedium)
            }
            items(stats.subjectStats, key = { it.subject }) { sub ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(sub.subject, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "${sub.sessionCount} session(s)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatHoursMinutes(sub.totalSeconds),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Text("Recent focus sessions (${state.allSessions.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(state.allSessions, key = { it.id }) { session ->
            val timeStr = Instant.ofEpochMilli(session.startedAtEpochMs)
                .atZone(zoneId)
                .format(timeFormatter)
            val label = session.subjectTag.ifBlank { session.linkedTaskTitle ?: "Focus session" }
            val statusColor = when (session.status) {
                FocusSessionStatus.COMPLETED -> StatusHealthy
                FocusSessionStatus.INTERRUPTED -> StatusDanger
                FocusSessionStatus.RUNNING -> MaterialTheme.colorScheme.primary
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "$timeStr • ${session.targetDurationSeconds / 60}m",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (session.status == FocusSessionStatus.COMPLETED) {
                            CreditFormatters.formatSignedDelta(session.creditedSeconds)
                        } else {
                            session.status.name
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = statusColor
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String) {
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

private fun formatHoursMinutes(totalSeconds: Int): String {
    val totalMinutes = totalSeconds.coerceAtLeast(0) / 60
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
}

@Composable
private fun RunningFocusSessionCard(
    running: FocusSession,
    clock: MonotonicClock,
    onExpired: () -> Unit,
    onRequestInterrupt: () -> Unit
) {
    val colors = AriseTheme.colors
    var nowElapsedMs by remember(running.id) { mutableLongStateOf(clock.elapsedRealtimeMs()) }
    LaunchedEffect(running.id, running.endElapsedRealtimeMs) {
        var reconciled = false
        while (!reconciled) {
            val now = clock.elapsedRealtimeMs()
            nowElapsedMs = now
            if (running.remainingSecondsAt(now) <= 0) {
                reconciled = true
                onExpired()
            } else {
                delay(500L)
            }
        }
    }

    val remainingSeconds = running.remainingSecondsAt(nowElapsedMs)
    val totalSeconds = running.targetDurationSeconds.coerceAtLeast(1)
    val progress = 1f - (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.focusBlue)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (running.isStudyMode) "STUDY MODE ACTIVE" else "FOCUS SESSION",
                style = MaterialTheme.typography.labelSmall,
                color = colors.focusBlue
            )
            FocusCircularTimerRing(
                progress = progress,
                size = 188.dp
            ) {
                Text(
                    text = formatDurationMmSs(remainingSeconds),
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.focusBlue
                )
            }
            val subtitle = listOfNotNull(
                running.linkedTaskTitle,
                running.subjectTag.takeIf { it.isNotBlank() }
            ).joinToString(" • ").ifBlank { "Deep work" }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.titleMedium,
                color = colors.secondaryGrey
            )
            if (running.isStudyMode) {
                Text(
                    text = "Blocking ${running.studyBlockedPackages.size} app(s) until completion",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.warningRed
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onRequestInterrupt,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("End early (0 credits)", color = colors.warningRed, maxLines = 1, softWrap = false)
            }
        }
    }
}
