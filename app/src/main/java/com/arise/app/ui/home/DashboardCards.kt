package com.arise.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arise.app.R
import com.arise.app.core.time.MonotonicClock
import com.arise.app.domain.model.NotificationPreferences
import com.arise.app.domain.model.RestrictedApp
import com.arise.app.domain.progress.DashboardProgressSummary
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.service.timer.RestTimerState
import com.arise.app.service.timer.RestTimerStatus
import com.arise.app.ui.components.AnimatedProgressTrack
import com.arise.app.ui.components.AriseIconActionButton
import com.arise.app.ui.theme.AriseTheme
import com.arise.app.ui.train.formatDurationMmSs
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun DashboardHeaderAndLevelCard(
    dashboard: DashboardProgressSummary
) {
    val colors = AriseTheme.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = dashboard.greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dashboard.formattedDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryGrey
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_trophy),
                            contentDescription = null,
                            tint = colors.xpViolet,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "LV. ${dashboard.xp.milestone.level} • ${dashboard.xp.milestone.title.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.xpViolet,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = "${dashboard.xp.totalXp} XP",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.xpViolet,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AnimatedProgressTrack(
                progress = dashboard.xp.progressFraction,
                color = colors.xpViolet
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today: +${dashboard.xp.todayTotalXp} XP (Workout +${dashboard.xp.todayWorkoutXp})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryGrey,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                dashboard.xp.milestone.nextLevelXp?.let { nextXp ->
                    Text(
                        text = "${(nextXp - dashboard.xp.totalXp).coerceAtLeast(0)} to next",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.xpViolet,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyScoreAndStatsCard(
    dashboard: DashboardProgressSummary,
    balanceSeconds: Int,
    onToggleSleepDone: () -> Unit
) {
    val colors = AriseTheme.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "DAILY SCORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryGrey
                    )
                    Text(
                        text = "${dashboard.todayScore.totalScore}/100",
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.workoutLime,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "7d avg ${dashboard.weeklyAverageScore} • 30d avg ${dashboard.monthlyAverageScore}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryGrey,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Streak: ${dashboard.streakDays} day(s)",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.xpViolet,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AnimatedProgressTrack(
                progress = dashboard.todayScore.totalScore / 100f,
                color = colors.workoutLime
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ScorePillar(
                    label = "Workout",
                    points = dashboard.todayScore.workoutOrRestPoints,
                    activeColor = colors.workoutLime
                )
                ScorePillar(
                    label = "Focus",
                    points = dashboard.todayScore.focusOrStudyPoints,
                    activeColor = colors.focusBlue
                )
                ScorePillar(
                    label = "Priorities",
                    points = dashboard.todayScore.threePrioritiesPoints,
                    activeColor = colors.xpViolet
                )
                ScorePillar(
                    label = "Sleep",
                    points = dashboard.todayScore.sleepRoutinePoints,
                    activeColor = colors.workoutLime
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.align(Alignment.CenterVertically)) {
                    Text(
                        text = "Workout ${formatDurationMmSs(dashboard.todayWorkoutDurationSeconds)} • Focus ${dashboard.todayFocusSeconds / 60}m",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryGrey
                    )
                    Text(
                        text = "Balance: ${CreditFormatters.formatSeconds(balanceSeconds)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (balanceSeconds <= 0) colors.warningRed else colors.workoutLime
                    )
                }
                AriseIconActionButton(
                    label = if (dashboard.sleepRoutineDoneToday) "Sleep ✓" else "Sleep +25",
                    onClick = onToggleSleepDone,
                    iconRes = R.drawable.ic_sleep,
                    filled = dashboard.sleepRoutineDoneToday,
                    accentColor = if (dashboard.sleepRoutineDoneToday) colors.workoutLime else null
                )
            }
        }
    }
}

@Composable
private fun ScorePillar(
    label: String,
    points: Int,
    activeColor: Color
) {
    val colors = AriseTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = colors.secondaryGrey,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "$points/25",
            style = MaterialTheme.typography.titleMedium,
            color = if (points == 25) activeColor else colors.inactiveGrey,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun MissionsAndPrioritiesCard(
    dashboard: DashboardProgressSummary,
    onTogglePriorityDone: (Long) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Today's missions (${dashboard.missions.completedMissionsCount}/3)",
                style = MaterialTheme.typography.titleMedium
            )
            DashboardMissionLine(
                label = if (dashboard.missions.isRestDayToday) "Workout (rest day counted)" else "Finish today's workout",
                done = dashboard.missions.workoutOrRestDone
            )
            DashboardMissionLine(
                label = "Complete 1 focus session",
                done = dashboard.missions.focusSessionDone
            )
            DashboardMissionLine(
                label = "Finish 3 priorities (${dashboard.missions.prioritiesCompletedCount}/${dashboard.missions.prioritiesSelectedCount.coerceAtLeast(3)})",
                done = dashboard.missions.threePrioritiesDone
            )

            if (dashboard.todayPriorities.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Pinned priorities",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                dashboard.todayPriorities.forEach { task ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = task.isCompleted,
                            onCheckedChange = { onTogglePriorityDone(task.id) }
                        )
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardMissionLine(label: String, done: Boolean) {
    val colors = AriseTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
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
fun AllowanceAndAppCapsCard(
    spentTodaySeconds: Int,
    dailyEntertainmentCapSeconds: Int,
    globalPerAppCapSeconds: Int,
    restrictedApps: Collection<RestrictedApp>,
    todayUsageByPkg: Map<String, Int>,
    overridesUsed: Int,
    overrideLimit: Int
) {
    val fraction = if (dailyEntertainmentCapSeconds > 0) {
        (spentTodaySeconds.toFloat() / dailyEntertainmentCapSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val colors = AriseTheme.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (fraction >= 0.9f) colors.warningRed else MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Allowance usage", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Overrides $overridesUsed/$overrideLimit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryGrey,
                    maxLines = 1,
                    softWrap = false
                )
            }

            AnimatedProgressTrack(
                progress = fraction,
                color = if (fraction >= 0.9f) colors.warningRed else colors.workoutLime
            )

            Text(
                text = "Entertainment today: ${CreditFormatters.formatSeconds(spentTodaySeconds)} / ${dailyEntertainmentCapSeconds / 60}m",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            restrictedApps.forEach { app ->
                val used = todayUsageByPkg[app.packageName] ?: 0
                val cap = app.perAppDailyCapSeconds ?: globalPerAppCapSeconds
                val capText = if (cap > 0) "${cap / 60}m cap" else "shared pool"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(app.appLabel, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "${CreditFormatters.formatSeconds(used)} • $capText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickActionsCard(
    restTimerState: RestTimerState,
    clock: MonotonicClock,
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
    onOpenAnalytics: () -> Unit
) {
    val colors = AriseTheme.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Quick actions", style = MaterialTheme.typography.titleMedium)

            if (restTimerState.status == RestTimerStatus.RUNNING) {
                RestTimerBanner(
                    restTimerState = restTimerState,
                    clock = clock,
                    onSkipRestTimer = onSkipRestTimer
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AriseIconActionButton(
                    label = "Workout",
                    iconRes = R.drawable.ic_nav_train,
                    filled = true,
                    accentColor = colors.workoutLime,
                    onClick = onStartWorkout
                )
                AriseIconActionButton(
                    label = "Focus",
                    iconRes = R.drawable.ic_nav_focus,
                    accentColor = colors.focusBlue,
                    onClick = onStartFocus
                )
                AriseIconActionButton(
                    label = "Add task",
                    iconRes = R.drawable.ic_goals,
                    onClick = onAddTask
                )
                AriseIconActionButton(
                    label = "Wallet",
                    iconRes = R.drawable.ic_nav_wallet,
                    onClick = onOpenWallet
                )
                AriseIconActionButton(
                    label = "Rest timer",
                    onClick = onStartRestTimer
                )
                AriseIconActionButton(
                    label = "Reflect",
                    iconRes = R.drawable.ic_journal,
                    onClick = onWriteReflection
                )
                AriseIconActionButton(
                    label = "Journal",
                    iconRes = R.drawable.ic_journal,
                    accentColor = colors.xpViolet,
                    onClick = onOpenJournal
                )
                AriseIconActionButton(
                    label = "Sleep",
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
}

@Composable
private fun RestTimerBanner(
    restTimerState: RestTimerState,
    clock: MonotonicClock,
    onSkipRestTimer: () -> Unit
) {
    var nowElapsedMs by remember { mutableLongStateOf(clock.elapsedRealtimeMs()) }
    LaunchedEffect(restTimerState.status, restTimerState.endElapsedRealtimeMs) {
        while (restTimerState.status == RestTimerStatus.RUNNING) {
            nowElapsedMs = clock.elapsedRealtimeMs()
            delay(500L)
        }
    }
    val rem = restTimerState.remainingSecondsAt(nowElapsedMs)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Rest timer active: ${formatDurationMmSs(rem)}",
            style = MaterialTheme.typography.bodyLarge,
            color = AriseTheme.colors.workoutLime,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        TextButton(onClick = onSkipRestTimer) {
            Text("Stop", maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun ReflectionDialog(
    initialContent: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var content by remember(initialContent) { mutableStateOf(initialContent) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Today's reflection") },
        text = {
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("What worked today? What needs adjusting?") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(content)
                    onDismiss()
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NotificationSettingsDialog(
    initial: NotificationPreferences,
    onDismiss: () -> Unit,
    onSave: (NotificationPreferences) -> Unit
) {
    var draft by remember(initial) { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Local notifications") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NotificationToggleWithTime(
                    title = "Workout reminder",
                    enabled = draft.workoutReminderEnabled,
                    hour = draft.workoutHour,
                    minute = draft.workoutMinute,
                    onToggle = { draft = draft.copy(workoutReminderEnabled = it) },
                    onHourChange = { draft = draft.copy(workoutHour = it) },
                    onMinuteChange = { draft = draft.copy(workoutMinute = it) }
                )
                SimpleNotificationToggle(
                    title = "Rest-timer end",
                    enabled = draft.restTimerEndEnabled,
                    onToggle = { draft = draft.copy(restTimerEndEnabled = it) }
                )
                SimpleNotificationToggle(
                    title = "Focus complete",
                    enabled = draft.focusCompleteEnabled,
                    onToggle = { draft = draft.copy(focusCompleteEnabled = it) }
                )
                NotificationToggleWithTime(
                    title = "Study reminder",
                    enabled = draft.studyReminderEnabled,
                    hour = draft.studyHour,
                    minute = draft.studyMinute,
                    onToggle = { draft = draft.copy(studyReminderEnabled = it) },
                    onHourChange = { draft = draft.copy(studyHour = it) },
                    onMinuteChange = { draft = draft.copy(studyMinute = it) }
                )
                SimpleNotificationToggle(
                    title = "Allowance warnings (90% & exhausted)",
                    enabled = draft.allowanceWarningsEnabled,
                    onToggle = { draft = draft.copy(allowanceWarningsEnabled = it) }
                )
                NotificationToggleWithTime(
                    title = "Pending priority or deadline",
                    enabled = draft.pendingPriorityDeadlineEnabled,
                    hour = draft.priorityHour,
                    minute = draft.priorityMinute,
                    onToggle = { draft = draft.copy(pendingPriorityDeadlineEnabled = it) },
                    onHourChange = { draft = draft.copy(priorityHour = it) },
                    onMinuteChange = { draft = draft.copy(priorityMinute = it) }
                )
                NotificationToggleWithTime(
                    title = "Bedtime",
                    enabled = draft.bedtimeReminderEnabled,
                    hour = draft.bedtimeHour,
                    minute = draft.bedtimeMinute,
                    onToggle = { draft = draft.copy(bedtimeReminderEnabled = it) },
                    onHourChange = { draft = draft.copy(bedtimeHour = it) },
                    onMinuteChange = { draft = draft.copy(bedtimeMinute = it) }
                )
                NotificationToggleWithTime(
                    title = "Wake-up",
                    enabled = draft.wakeUpReminderEnabled,
                    hour = draft.wakeHour,
                    minute = draft.wakeMinute,
                    onToggle = { draft = draft.copy(wakeUpReminderEnabled = it) },
                    onHourChange = { draft = draft.copy(wakeHour = it) },
                    onMinuteChange = { draft = draft.copy(wakeMinute = it) }
                )
                NotificationToggleWithTime(
                    title = "Daily reflection",
                    enabled = draft.dailyReflectionEnabled,
                    hour = draft.reflectionHour,
                    minute = draft.reflectionMinute,
                    onToggle = { draft = draft.copy(dailyReflectionEnabled = it) },
                    onHourChange = { draft = draft.copy(reflectionHour = it) },
                    onMinuteChange = { draft = draft.copy(reflectionMinute = it) }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(draft)
                    onDismiss()
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SimpleNotificationToggle(
    title: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun NotificationToggleWithTime(
    title: String,
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onToggle: (Boolean) -> Unit,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (enabled) {
                    Text(
                        text = String.format(Locale.US, "Scheduled at %02d:%02d", hour, minute),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        if (enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = hour.toString(),
                    onValueChange = { raw ->
                        val v = raw.filter(Char::isDigit).toIntOrNull() ?: 0
                        onHourChange(v.coerceIn(0, 23))
                    },
                    label = { Text("Hour (0–23)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minute.toString(),
                    onValueChange = { raw ->
                        val v = raw.filter(Char::isDigit).toIntOrNull() ?: 0
                        onMinuteChange(v.coerceIn(0, 59))
                    },
                    label = { Text("Min (0–59)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
