package com.arise.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.arise.app.domain.model.NotificationPreferences
import com.arise.app.domain.model.RestrictedApp
import com.arise.app.domain.progress.DashboardProgressSummary
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.service.timer.RestTimerState
import com.arise.app.service.timer.RestTimerStatus
import com.arise.app.ui.theme.StatusHealthy
import com.arise.app.ui.theme.StatusWarning
import com.arise.app.ui.train.formatDurationMmSs
import java.util.Locale

@Composable
fun DashboardHeaderAndLevelCard(
    dashboard: DashboardProgressSummary
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = dashboard.greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = dashboard.formattedDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "LV. ${dashboard.xp.milestone.level} • ${dashboard.xp.milestone.title.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${dashboard.xp.totalXp} XP",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            LinearProgressIndicator(
                progress = { dashboard.xp.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Today: +${dashboard.xp.todayTotalXp} XP (Workout +${dashboard.xp.todayWorkoutXp} XP)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                dashboard.xp.milestone.nextLevelXp?.let { nextXp ->
                    Text(
                        text = "${(nextXp - dashboard.xp.totalXp).coerceAtLeast(0)} XP to next",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun DailyScoreAndStatsCard(
    dashboard: DashboardProgressSummary,
    balanceSeconds: Int,
    onToggleSleepDone: () -> Unit
) {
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${dashboard.todayScore.totalScore}/100",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "7d avg ${dashboard.weeklyAverageScore} • 30d avg ${dashboard.monthlyAverageScore}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Streak: ${dashboard.streakDays} day(s)",
                        style = MaterialTheme.typography.titleMedium,
                        color = StatusHealthy
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ScorePillar("Workout", dashboard.todayScore.workoutOrRestPoints)
                ScorePillar("Focus", dashboard.todayScore.focusOrStudyPoints)
                ScorePillar("Priorities", dashboard.todayScore.threePrioritiesPoints)
                ScorePillar("Sleep", dashboard.todayScore.sleepRoutinePoints)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Workout ${formatDurationMmSs(dashboard.todayWorkoutDurationSeconds)} • Focus ${dashboard.todayFocusSeconds / 60}m • Bal ${CreditFormatters.formatSeconds(balanceSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onToggleSleepDone,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (dashboard.sleepRoutineDoneToday) "Sleep ✓" else "Sleep +25")
                }
            }
        }
    }
}

@Composable
private fun ScorePillar(label: String, points: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "$points/25",
            style = MaterialTheme.typography.titleMedium,
            color = if (points == 25) StatusHealthy else MaterialTheme.colorScheme.onSurface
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = if (done) "DONE" else "OPEN",
            style = MaterialTheme.typography.labelSmall,
            color = if (done) StatusHealthy else StatusWarning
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Allowance usage", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Overrides $overridesUsed/$overrideLimit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = if (fraction >= 0.9f) StatusWarning else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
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
    nowElapsedMs: Long,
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
                val rem = restTimerState.remainingSecondsAt(nowElapsedMs)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rest timer active: ${formatDurationMmSs(rem)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = onSkipRestTimer) { Text("Stop") }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onStartWorkout, shape = RoundedCornerShape(10.dp)) {
                    Text("Start workout")
                }
                OutlinedButton(onClick = onStartFocus, shape = RoundedCornerShape(10.dp)) {
                    Text("Start focus")
                }
                OutlinedButton(onClick = onAddTask, shape = RoundedCornerShape(10.dp)) {
                    Text("Add task")
                }
                OutlinedButton(onClick = onOpenWallet, shape = RoundedCornerShape(10.dp)) {
                    Text("Open wallet")
                }
                OutlinedButton(onClick = onStartRestTimer, shape = RoundedCornerShape(10.dp)) {
                    Text("Start rest timer")
                }
                OutlinedButton(onClick = onWriteReflection, shape = RoundedCornerShape(10.dp)) {
                    Text("Write reflection")
                }
                OutlinedButton(onClick = onOpenJournal, shape = RoundedCornerShape(10.dp)) {
                    Text("View journal")
                }
                OutlinedButton(onClick = onOpenSleepRoutine, shape = RoundedCornerShape(10.dp)) {
                    Text("Sleep routine")
                }
                OutlinedButton(onClick = onOpenGoals, shape = RoundedCornerShape(10.dp)) {
                    Text("Goals")
                }
                OutlinedButton(onClick = onOpenAnalytics, shape = RoundedCornerShape(10.dp)) {
                    Text("Analytics")
                }
            }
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
