package com.arise.app.ui.focus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.InstalledAppInfo
import com.arise.app.domain.model.TaskPriority
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.productivity.FocusRewardResult
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.ui.components.AppIconImage
import com.arise.app.ui.theme.StatusDanger
import com.arise.app.ui.theme.StatusHealthy
import com.arise.app.ui.theme.StatusWarning

@Composable
fun TaskEditorDialog(
    initial: FocusTask?,
    onDismiss: () -> Unit,
    onSave: (id: Long, title: String, notes: String, category: String, priority: TaskPriority, deadlineDate: String?) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var category by remember(initial) { mutableStateOf(initial?.category ?: "Study") }
    var priority by remember(initial) { mutableStateOf(initial?.priority ?: TaskPriority.MEDIUM) }
    var deadline by remember(initial) { mutableStateOf(initial?.deadlineDate ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add task" else "Edit task") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (e.g. DSA, AI, College)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Priority", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.displayName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it },
                    label = { Text("Deadline (YYYY-MM-DD, optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        initial?.id ?: 0L,
                        title,
                        notes,
                        category,
                        priority,
                        deadline.trim().takeIf { it.isNotBlank() }
                    )
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (initial != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(initial.id)
                            onDismiss()
                        }
                    ) {
                        Text("Delete", color = StatusDanger)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun FocusRatesDialog(
    settings: WalletSettings,
    onDismiss: () -> Unit,
    onSave: (r25: Int, r45: Int, r50: Int, r90: Int, customPerMin: Int) -> Unit
) {
    var r25 by remember(settings) { mutableStateOf((settings.focusReward25MinSeconds / 60).toString()) }
    var r45 by remember(settings) { mutableStateOf((settings.focusReward45MinSeconds / 60).toString()) }
    var r50 by remember(settings) { mutableStateOf((settings.focusReward50MinSeconds / 60).toString()) }
    var r90 by remember(settings) { mutableStateOf((settings.focusReward90MinSeconds / 60).toString()) }
    var customPerMin by remember(settings) {
        mutableStateOf(settings.focusCustomRewardPerMinuteSeconds.toString())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Focus reward rates") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = r25,
                    onValueChange = { r25 = it.filter(Char::isDigit) },
                    label = { Text("25 min session reward (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = r45,
                    onValueChange = { r45 = it.filter(Char::isDigit) },
                    label = { Text("45 min session reward (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = r50,
                    onValueChange = { r50 = it.filter(Char::isDigit) },
                    label = { Text("50 min session reward (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = r90,
                    onValueChange = { r90 = it.filter(Char::isDigit) },
                    label = { Text("90 min session reward (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customPerMin,
                    onValueChange = { customPerMin = it.filter(Char::isDigit) },
                    label = { Text("Custom duration rate (sec per focus min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (r25.toIntOrNull() ?: 5) * 60,
                        (r45.toIntOrNull() ?: 10) * 60,
                        (r50.toIntOrNull() ?: 12) * 60,
                        (r90.toIntOrNull() ?: 25) * 60,
                        customPerMin.toIntOrNull() ?: 12
                    )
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
fun StudyModeAppsPickerDialog(
    apps: List<InstalledAppInfo>,
    studyWhitelistPackages: Set<String>,
    initialSelected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    val selected = remember(initialSelected) {
        mutableStateListOf<String>().apply { addAll(initialSelected) }
    }
    val selectable = remember(apps, studyWhitelistPackages) {
        apps.filter { !it.isEssential && it.packageName !in studyWhitelistPackages }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apps blocked in Study mode") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(selectable, key = { it.packageName }) { app ->
                    val checked = app.packageName in selected
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selected.remove(app.packageName)
                                else selected.add(app.packageName)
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
                                AppIconImage(packageName = app.packageName, appLabel = app.label, size = 28.dp)
                                Text(app.label, style = MaterialTheme.typography.bodyLarge)
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (checked) selected.remove(app.packageName)
                                    else selected.add(app.packageName)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selected.toSet()) }) { Text("Done (${selected.size})") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun FocusRewardDialog(
    reward: FocusRewardResult,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Focus session complete") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${reward.subjectLabel} • ${reward.durationMinutes} min",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = CreditFormatters.formatSignedDelta(reward.creditedSeconds),
                    style = MaterialTheme.typography.displayLarge,
                    color = if (reward.creditedSeconds > 0) StatusHealthy else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Wallet balance: ${CreditFormatters.formatSeconds(reward.newBalanceSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (reward.capHit && !reward.capNotice.isNullOrBlank()) {
                    Text(
                        text = reward.capNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusWarning
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}
