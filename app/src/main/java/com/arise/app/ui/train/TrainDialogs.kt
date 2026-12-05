package com.arise.app.ui.train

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.arise.app.data.training.EditableWorkoutSetInput
import com.arise.app.data.training.RoutineExerciseInput
import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.Routine
import com.arise.app.domain.model.RoutineWithExercises
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.ui.theme.StatusDanger
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseEditorDialog(
    initial: Exercise?,
    onDismiss: () -> Unit,
    onSave: (Exercise) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var category by remember(initial) { mutableStateOf(initial?.category ?: ExerciseCategory.CHEST) }
    var trackingType by remember(initial) {
        mutableStateOf(initial?.trackingType ?: ExerciseTrackingType.REPS)
    }
    var setsText by remember(initial) { mutableStateOf((initial?.targetSets ?: 3).toString()) }
    var targetText by remember(initial) {
        mutableStateOf((initial?.targetRepsOrSeconds ?: 12).toString())
    }
    var restText by remember(initial) { mutableStateOf((initial?.restSeconds ?: 60).toString()) }
    var rateText by remember(initial) {
        mutableStateOf(
            (initial?.creditSecondsPerUnit ?: Exercise.DEFAULT_CREDIT_SECONDS_PER_UNIT).toString()
        )
    }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add exercise" else "Edit exercise") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExerciseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.displayName) }
                        )
                    }
                }

                Text("Tracking unit", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExerciseTrackingType.entries.forEach { type ->
                        FilterChip(
                            selected = trackingType == type,
                            onClick = { trackingType = type },
                            label = { Text(type.displayName) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { setsText = it.filter(Char::isDigit) },
                        label = { Text("Target sets") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter(Char::isDigit) },
                        label = {
                            Text(
                                if (trackingType == ExerciseTrackingType.REPS) "Target reps" else "Target sec"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = restText,
                    onValueChange = { restText = it.filter(Char::isDigit) },
                    label = { Text("Rest time (seconds)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it.filter(Char::isDigit) },
                    label = {
                        Text(
                            if (trackingType == ExerciseTrackingType.REPS) {
                                "Reward rate (seconds per rep)"
                            } else {
                                "Reward rate (seconds per second)"
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        Exercise(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            category = category,
                            trackingType = trackingType,
                            targetSets = (setsText.toIntOrNull() ?: 3).coerceAtLeast(1),
                            targetRepsOrSeconds = (targetText.toIntOrNull() ?: 10).coerceAtLeast(1),
                            restSeconds = (restText.toIntOrNull() ?: 60).coerceAtLeast(5),
                            creditSecondsPerUnit = (rateText.toIntOrNull() ?: 0).coerceAtLeast(0),
                            notes = notes.trim()
                        )
                    )
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
fun RoutineEditorDialog(
    initial: RoutineWithExercises?,
    allExercises: List<Exercise>,
    onDismiss: () -> Unit,
    onSave: (Routine, List<RoutineExerciseInput>) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    var name by remember(initial) { mutableStateOf(initial?.routine?.name ?: "") }
    var notes by remember(initial) { mutableStateOf(initial?.routine?.notes ?: "") }
    val selectedItems = remember(initial) {
        mutableStateListOf<RoutineDraftItem>().apply {
            initial?.items?.forEach { item ->
                add(
                    RoutineDraftItem(
                        exercise = item.exercise,
                        overrideSets = item.overrideTargetSets,
                        overrideTarget = item.overrideTargetRepsOrSeconds,
                        overrideRest = item.overrideRestSeconds
                    )
                )
            }
        }
    }
    var showAddExercisePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New routine" else "Edit routine") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Exercises (${selectedItems.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = { showAddExercisePicker = true }) {
                        Text("+ Add exercise")
                    }
                }

                if (selectedItems.isEmpty()) {
                    Text(
                        text = "Add exercises to build this routine.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(selectedItems) { index, draft ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${index + 1}. ${draft.exercise.name}",
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        val unit = if (draft.exercise.trackingType == ExerciseTrackingType.REPS) "reps" else "s"
                                        Text(
                                            text = "${draft.overrideSets ?: draft.exercise.targetSets} x ${draft.overrideTarget ?: draft.exercise.targetRepsOrSeconds} $unit • ${draft.overrideRest ?: draft.exercise.restSeconds}s rest",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row {
                                        TextButton(
                                            enabled = index > 0,
                                            onClick = {
                                                val moved = selectedItems.removeAt(index)
                                                selectedItems.add(index - 1, moved)
                                            }
                                        ) { Text("↑") }
                                        TextButton(
                                            enabled = index < selectedItems.lastIndex,
                                            onClick = {
                                                val moved = selectedItems.removeAt(index)
                                                selectedItems.add(index + 1, moved)
                                            }
                                        ) { Text("↓") }
                                        TextButton(
                                            onClick = { selectedItems.removeAt(index) }
                                        ) { Text("×", color = StatusDanger) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && selectedItems.isNotEmpty(),
                onClick = {
                    onSave(
                        Routine(
                            id = initial?.routine?.id ?: 0L,
                            name = name.trim(),
                            notes = notes.trim()
                        ),
                        selectedItems.map {
                            RoutineExerciseInput(
                                exerciseId = it.exercise.id,
                                overrideTargetSets = it.overrideSets,
                                overrideTargetRepsOrSeconds = it.overrideTarget,
                                overrideRestSeconds = it.overrideRest
                            )
                        }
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
                            onDelete(initial.routine.id)
                            onDismiss()
                        }
                    ) {
                        Text("Delete", color = StatusDanger)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )

    if (showAddExercisePicker) {
        ExercisePickerDialog(
            exercises = allExercises,
            onDismiss = { showAddExercisePicker = false },
            onSelect = { exercise ->
                selectedItems.add(RoutineDraftItem(exercise = exercise))
                showAddExercisePicker = false
            }
        )
    }
}

private data class RoutineDraftItem(
    val exercise: Exercise,
    val overrideSets: Int? = null,
    val overrideTarget: Int? = null,
    val overrideRest: Int? = null
)

@Composable
fun ExercisePickerDialog(
    exercises: List<Exercise>,
    onDismiss: () -> Unit,
    onSelect: (Exercise) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose exercise") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(exercises) { _, exercise ->
                    OutlinedButton(
                        onClick = { onSelect(exercise) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(exercise.name)
                            Text(
                                text = exercise.category.displayName,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun PastWorkoutEditorDialog(
    sessionWithSets: WorkoutSessionWithSets,
    allExercises: List<Exercise>,
    onDismiss: () -> Unit,
    onSave: (
        sessionId: Long,
        title: String,
        startedAtEpochMs: Long,
        activeDurationSeconds: Int,
        notes: String,
        editedSets: List<EditableWorkoutSetInput>
    ) -> Unit,
    onDelete: (Long) -> Unit
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val initialDate = remember(sessionWithSets) {
        Instant.ofEpochMilli(sessionWithSets.session.startedAtEpochMs)
            .atZone(zoneId)
            .toLocalDate()
    }
    var title by remember(sessionWithSets) { mutableStateOf(sessionWithSets.session.title) }
    var dateText by remember(sessionWithSets) {
        mutableStateOf(initialDate.format(DateTimeFormatter.ISO_LOCAL_DATE))
    }
    var durationMinutesText by remember(sessionWithSets) {
        mutableStateOf((sessionWithSets.session.activeDurationSeconds / 60).toString())
    }
    var durationSecondsText by remember(sessionWithSets) {
        mutableStateOf((sessionWithSets.session.activeDurationSeconds % 60).toString())
    }
    var notes by remember(sessionWithSets) { mutableStateOf(sessionWithSets.session.notes) }

    val editableSets = remember(sessionWithSets) {
        mutableStateListOf<EditableWorkoutSetInput>().apply {
            sessionWithSets.sets.forEach { set ->
                add(
                    EditableWorkoutSetInput(
                        id = set.id,
                        exerciseId = set.exerciseId,
                        exerciseName = set.exerciseName,
                        category = set.category,
                        trackingType = set.trackingType,
                        repsOrSeconds = set.repsOrSeconds,
                        completedAtEpochMs = set.completedAtEpochMs
                    )
                )
            }
        }
    }
    var showAddSetPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit past workout") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Workout title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = durationMinutesText,
                        onValueChange = { durationMinutesText = it.filter(Char::isDigit) },
                        label = { Text("Duration (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationSecondsText,
                        onValueChange = { durationSecondsText = it.filter(Char::isDigit) },
                        label = { Text("Sec") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sets (${editableSets.size})", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showAddSetPicker = true }) {
                        Text("+ Add set")
                    }
                }

                editableSets.forEachIndexed { idx, setInput ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(setInput.exerciseName, style = MaterialTheme.typography.bodyLarge)
                                val unit = if (setInput.trackingType == ExerciseTrackingType.REPS) "reps" else "sec"
                                Text(
                                    text = "Set ${idx + 1} • $unit",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        val next = (setInput.repsOrSeconds - 1).coerceAtLeast(1)
                                        editableSets[idx] = setInput.copy(repsOrSeconds = next)
                                    }
                                ) { Text("-") }
                                Text(
                                    text = setInput.repsOrSeconds.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                TextButton(
                                    onClick = {
                                        editableSets[idx] = setInput.copy(repsOrSeconds = setInput.repsOrSeconds + 1)
                                    }
                                ) { Text("+") }
                                TextButton(onClick = { editableSets.removeAt(idx) }) {
                                    Text("×", color = StatusDanger)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedDate = runCatching {
                        LocalDate.parse(dateText.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
                    }.getOrDefault(initialDate)
                    val originalTime = Instant.ofEpochMilli(sessionWithSets.session.startedAtEpochMs)
                        .atZone(zoneId)
                        .toLocalTime()
                    val updatedStartMs = parsedDate.atTime(originalTime).atZone(zoneId).toInstant().toEpochMilli()
                    val mins = durationMinutesText.toIntOrNull() ?: 0
                    val secs = (durationSecondsText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    onSave(
                        sessionWithSets.session.id,
                        title,
                        updatedStartMs,
                        mins * 60 + secs,
                        notes,
                        editableSets.toList()
                    )
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        onDelete(sessionWithSets.session.id)
                        onDismiss()
                    }
                ) {
                    Text("Delete", color = StatusDanger)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )

    if (showAddSetPicker) {
        ExercisePickerDialog(
            exercises = allExercises,
            onDismiss = { showAddSetPicker = false },
            onSelect = { ex ->
                editableSets.add(
                    EditableWorkoutSetInput(
                        exerciseId = ex.id,
                        exerciseName = ex.name,
                        category = ex.category,
                        trackingType = ex.trackingType,
                        repsOrSeconds = ex.targetRepsOrSeconds,
                        completedAtEpochMs = sessionWithSets.session.startedAtEpochMs
                    )
                )
                showAddSetPicker = false
            }
        )
    }
}

fun formatDurationMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
