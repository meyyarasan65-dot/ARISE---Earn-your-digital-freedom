package com.arise.app.ui.phase7

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.arise.app.domain.model.DailyReflection
import com.arise.app.ui.theme.StatusDanger
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ReflectionJournalScreen(
    onBack: () -> Unit,
    viewModel: ReflectionJournalViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingEntry by remember { mutableStateOf<Pair<String, String>?>(null) }
    var deleteTargetDate by remember { mutableStateOf<String?>(null) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.US) }
    val zoneId = remember { ZoneId.systemDefault() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Phase7ScreenHeader(
                eyebrow = "REFLECTION JOURNAL",
                title = "Daily Reflections",
                subtitle = "Every written reflection is stored locally in ARISE by date.",
                onBack = onBack
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::updateQuery,
                    label = { Text("Search reflections or YYYY-MM-DD") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val todayContent = state.entries
                            .firstOrNull { it.localDate == state.todayDate }
                            ?.content
                            .orEmpty()
                        editingEntry = state.todayDate to todayContent
                    }
                ) {
                    Text(if (state.todayHasEntry) "Edit today" else "Write today")
                }
            }
        }

        if (state.entries.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No reflections yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (state.query.isBlank()) {
                                "Tap 'Write today' above or 'Write reflection' on Home to record your first entry."
                            } else {
                                "No reflections match \"${state.query}\"."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.entries, key = { it.localDate }) { entry ->
                ReflectionEntryCard(
                    entry = entry,
                    isToday = entry.localDate == state.todayDate,
                    formattedDate = formatLocalDate(entry.localDate, dateFormatter),
                    updatedAtText = Instant.ofEpochMilli(entry.updatedAtEpochMs)
                        .atZone(zoneId)
                        .toLocalTime()
                        .format(timeFormatter),
                    onEdit = { editingEntry = entry.localDate to entry.content },
                    onDelete = { deleteTargetDate = entry.localDate }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    editingEntry?.let { (date, initialContent) ->
        JournalEntryEditorDialog(
            localDate = date,
            initialContent = initialContent,
            onDismiss = { editingEntry = null },
            onSave = { updatedText ->
                viewModel.saveReflection(date, updatedText)
                editingEntry = null
            }
        )
    }

    deleteTargetDate?.let { date ->
        AlertDialog(
            onDismissRequest = { deleteTargetDate = null },
            title = { Text("Delete reflection?") },
            text = { Text("Remove the reflection logged for $date permanently?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteReflection(date)
                        deleteTargetDate = null
                    }
                ) {
                    Text("Delete", color = StatusDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetDate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ReflectionEntryCard(
    entry: DailyReflection,
    isToday: Boolean,
    formattedDate: String,
    updatedAtText: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isToday) "$formattedDate • Today" else formattedDate,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Updated at $updatedAtText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    TextButton(onClick = onEdit) { Text("Edit") }
                    TextButton(onClick = onDelete) { Text("Delete", color = StatusDanger) }
                }
            }
            Text(
                text = entry.content,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun JournalEntryEditorDialog(
    localDate: String,
    initialContent: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var content by remember(localDate, initialContent) { mutableStateOf(initialContent) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reflection • $localDate") },
        text = {
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("What worked today? What needs adjusting?") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onSave(content) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun Phase7ScreenHeader(
    eyebrow: String,
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(eyebrow, style = MaterialTheme.typography.labelSmall)
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("Back")
            }
        }
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatLocalDate(raw: String, formatter: DateTimeFormatter): String =
    runCatching { LocalDate.parse(raw).format(formatter) }.getOrDefault(raw)
