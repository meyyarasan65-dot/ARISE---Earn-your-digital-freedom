package com.arise.app.ui.phase7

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arise.app.domain.model.NotificationPreferences
import com.arise.app.ui.theme.StatusDanger
import com.arise.app.ui.theme.StatusHealthy
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepRoutineScreen(
    onBack: () -> Unit,
    viewModel: SleepRoutineViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var newStepTitle by remember { mutableStateOf("") }
    var showScheduleDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Phase7ScreenHeader(
                eyebrow = "SLEEP ROUTINE",
                title = "Wind-Down & Schedule",
                subtitle = "Track your evening wind-down habits and bedside schedule.",
                onBack = onBack
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text(
                    text = "Habit tracker only — ARISE provides reminders and consistency logging, with no medical or health claims.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (state.doneToday) StatusHealthy else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Today's sleep routine (+25 daily score)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (state.doneToday) "Logged as completed for ${state.todayDate}" else "Toggle on once your wind-down routine is complete",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.doneToday,
                        onCheckedChange = viewModel::toggleDoneToday
                    )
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("TARGET BEDTIME & WAKE SCHEDULE", style = MaterialTheme.typography.labelSmall)
                    val prefs = state.notificationPrefs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Bedtime reminder: ${formatHourMinute(prefs.bedtimeHour, prefs.bedtimeMinute)}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = if (prefs.bedtimeReminderEnabled) "On" else "Off",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (prefs.bedtimeReminderEnabled) StatusHealthy else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Wake-up reminder: ${formatHourMinute(prefs.wakeHour, prefs.wakeMinute)}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = if (prefs.wakeUpReminderEnabled) "On" else "Off",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (prefs.wakeUpReminderEnabled) StatusHealthy else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showScheduleDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Edit bedtime & wake alarms")
                    }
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("EVENING WIND-DOWN CHECKLIST", style = MaterialTheme.typography.labelSmall)
                    if (state.steps.isEmpty()) {
                        Text(
                            text = "No wind-down steps configured yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = viewModel::restoreDefaultSteps) {
                            Text("Load starter steps")
                        }
                    } else {
                        state.steps.forEach { step ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.toggleStepToday(step.id, !step.isCompletedToday)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = step.isCompletedToday,
                                            onCheckedChange = { checked ->
                                                viewModel.toggleStepToday(step.id, checked)
                                            }
                                        )
                                        Text(
                                            text = step.title,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                    TextButton(onClick = { viewModel.deleteStep(step.id) }) {
                                        Text("Remove", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newStepTitle,
                            onValueChange = { newStepTitle = it },
                            label = { Text("Add wind-down step") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                viewModel.addStep(newStepTitle)
                                newStepTitle = ""
                            },
                            enabled = newStepTitle.isNotBlank()
                        ) {
                            Text("Add")
                        }
                    }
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "LAST 14 DAYS (${state.completedIn14Days}/14 COMPLETED)",
                        style = MaterialTheme.typography.labelSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.recent14Days.forEach { day ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (day.completed) StatusHealthy else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Text(
                                    text = "${day.dayNumberLabel} ${if (day.completed) "✓" else "·"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (day.completed) StatusHealthy else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showScheduleDialog) {
        SleepScheduleDialog(
            initial = state.notificationPrefs,
            onDismiss = { showScheduleDialog = false },
            onSave = { bedOn, bedH, bedM, wakeOn, wakeH, wakeM ->
                viewModel.updateSleepSchedule(bedOn, bedH, bedM, wakeOn, wakeH, wakeM)
                showScheduleDialog = false
            }
        )
    }
}

@Composable
private fun SleepScheduleDialog(
    initial: NotificationPreferences,
    onDismiss: () -> Unit,
    onSave: (Boolean, Int, Int, Boolean, Int, Int) -> Unit
) {
    var bedEnabled by remember(initial) { mutableStateOf(initial.bedtimeReminderEnabled) }
    var bedHour by remember(initial) { mutableStateOf(initial.bedtimeHour.toString()) }
    var bedMin by remember(initial) { mutableStateOf(initial.bedtimeMinute.toString()) }
    var wakeEnabled by remember(initial) { mutableStateOf(initial.wakeUpReminderEnabled) }
    var wakeHour by remember(initial) { mutableStateOf(initial.wakeHour.toString()) }
    var wakeMin by remember(initial) { mutableStateOf(initial.wakeMinute.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep schedule alerts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bedtime alarm", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = bedEnabled, onCheckedChange = { bedEnabled = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bedHour,
                        onValueChange = { bedHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("Hour (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bedMin,
                        onValueChange = { bedMin = it.filter(Char::isDigit).take(2) },
                        label = { Text("Min (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Wake-up alarm", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = wakeEnabled, onCheckedChange = { wakeEnabled = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wakeHour,
                        onValueChange = { wakeHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("Hour (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wakeMin,
                        onValueChange = { wakeMin = it.filter(Char::isDigit).take(2) },
                        label = { Text("Min (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        bedEnabled,
                        bedHour.toIntOrNull() ?: initial.bedtimeHour,
                        bedMin.toIntOrNull() ?: initial.bedtimeMinute,
                        wakeEnabled,
                        wakeHour.toIntOrNull() ?: initial.wakeHour,
                        wakeMin.toIntOrNull() ?: initial.wakeMinute
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatHourMinute(hour: Int, minute: Int): String =
    String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
