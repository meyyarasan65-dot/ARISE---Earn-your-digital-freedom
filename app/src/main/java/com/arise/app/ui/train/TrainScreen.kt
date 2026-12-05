package com.arise.app.ui.train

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.RoutineWithExercises
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.training.HistoryGrouping
import com.arise.app.ui.theme.StatusHealthy
import com.arise.app.ui.theme.StatusWarning
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TrainScreen(
    onOpenWallet: () -> Unit = {},
    viewModel: TrainViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    state.pendingRewardConfirmation?.let { reward ->
        WorkoutRewardConfirmationScreen(
            reward = reward,
            onDone = viewModel::dismissRewardConfirmation,
            onOpenWallet = {
                viewModel.dismissRewardConfirmation()
                onOpenWallet()
            }
        )
        return
    }

    if (state.isWorkoutScreenOpen && state.activeSession != null) {
        ActiveWorkoutScreen(
            state = state,
            clock = viewModel.clock,
            onBackToTrain = viewModel::closeActiveWorkoutScreen,
            onPauseWorkout = viewModel::pauseWorkout,
            onResumeWorkout = viewModel::resumeWorkout,
            onFinishWorkout = viewModel::finishWorkout,
            onCancelWorkout = viewModel::cancelWorkout,
            onLogSet = viewModel::logSet,
            onUpdateSet = viewModel::updateActiveSet,
            onDeleteSet = viewModel::deleteActiveSet,
            onStartRest = viewModel::startRestTimer,
            onPauseRest = viewModel::pauseRestTimer,
            onResumeRest = viewModel::resumeRestTimer,
            onResetRest = viewModel::resetRestTimer,
            onAddRest15 = { viewModel.addRestSeconds(15) },
            onSkipRest = viewModel::skipRestTimer,
            onDismissRestCompleted = viewModel::dismissRestCompleted,
            onSetDefaultRestSeconds = viewModel::setDefaultRestSeconds,
            onSetAutoStartRest = viewModel::setAutoStartRest,
            onReconcileRestTimer = viewModel::reconcileRestTimer
        )
        return
    }

    var editingExercise by remember { mutableStateOf<Exercise?>(null) }
    var showNewExerciseDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<RoutineWithExercises?>(null) }
    var showNewRoutineDialog by remember { mutableStateOf(false) }
    var editingPastSession by remember { mutableStateOf<WorkoutSessionWithSets?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = state.selectedSubTab.ordinal) {
            TrainSubTab.entries.forEach { tab ->
                Tab(
                    selected = state.selectedSubTab == tab,
                    onClick = { viewModel.selectSubTab(tab) },
                    text = { Text(tab.label) }
                )
            }
        }

        when (state.selectedSubTab) {
            TrainSubTab.OVERVIEW -> TrainOverviewContent(
                state = state,
                onResumeActive = viewModel::openActiveWorkoutScreen,
                onStartEmpty = viewModel::startEmptyWorkout,
                onStartRoutine = viewModel::startRoutineWorkout
            )
            TrainSubTab.EXERCISES -> ExerciseLibraryContent(
                state = state,
                onAddExercise = { showNewExerciseDialog = true },
                onEditExercise = { editingExercise = it }
            )
            TrainSubTab.ROUTINES -> RoutinesContent(
                state = state,
                onNewRoutine = { showNewRoutineDialog = true },
                onEditRoutine = { editingRoutine = it },
                onStartRoutine = viewModel::startRoutineWorkout
            )
            TrainSubTab.HISTORY -> HistoryContent(
                state = state,
                onSetGrouping = viewModel::setHistoryGrouping,
                onSelectCategory = viewModel::setHistoryCategoryFilter,
                onSelectExercise = viewModel::setHistoryExerciseFilter,
                onEditSession = { editingPastSession = it }
            )
        }
    }

    if (showNewExerciseDialog || editingExercise != null) {
        ExerciseEditorDialog(
            initial = editingExercise,
            onDismiss = {
                showNewExerciseDialog = false
                editingExercise = null
            },
            onSave = viewModel::saveExercise,
            onDelete = editingExercise?.let { ex -> { viewModel.deleteExercise(ex.id) } }
        )
    }

    if (showNewRoutineDialog || editingRoutine != null) {
        RoutineEditorDialog(
            initial = editingRoutine,
            allExercises = state.exercises,
            onDismiss = {
                showNewRoutineDialog = false
                editingRoutine = null
            },
            onSave = viewModel::saveRoutine,
            onDelete = editingRoutine?.let { r -> { viewModel.deleteRoutine(r.routine.id) } }
        )
    }

    editingPastSession?.let { past ->
        PastWorkoutEditorDialog(
            sessionWithSets = past,
            allExercises = state.exercises,
            onDismiss = { editingPastSession = null },
            onSave = viewModel::updatePastSession,
            onDelete = viewModel::deletePastSession
        )
    }
}

@Composable
private fun TrainOverviewContent(
    state: TrainUiState,
    onResumeActive: () -> Unit,
    onStartEmpty: () -> Unit,
    onStartRoutine: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (state.activeSession != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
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
                                text = "WORKOUT IN PROGRESS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = state.activeSession.session.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${state.activeSession.sets.size} sets logged",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(onClick = onResumeActive, shape = RoundedCornerShape(10.dp)) {
                            Text("Resume")
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = if (state.activeSession != null) onResumeActive else onStartEmpty,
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
                    text = if (state.activeSession != null) "Resume active workout" else "Start empty workout",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (state.routines.isNotEmpty()) {
            item {
                Text(
                    text = "Quick start routines",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(state.routines, key = { it.routine.id }) { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.routine.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = item.items.joinToString(" • ") { it.exercise.name }
                                    .ifBlank { "No exercises" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { onStartRoutine(item.routine.id) },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Start")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Muscle groups — last trained",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(state.muscleGroupStatuses, key = { it.category.name }) { status ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = status.category.displayName,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = status.statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (status.needsAttention) StatusWarning else StatusHealthy
                        )
                    }
                    Text(
                        text = status.lastTrainedDate?.toString() ?: "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseLibraryContent(
    state: TrainUiState,
    onAddExercise: () -> Unit,
    onEditExercise: (Exercise) -> Unit
) {
    var selectedCategory by remember { mutableStateOf<ExerciseCategory?>(null) }
    val filtered = remember(state.exercises, selectedCategory) {
        if (selectedCategory == null) state.exercises
        else state.exercises.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = onAddExercise,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Add exercise")
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") }
                )
                ExerciseCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.displayName) }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { exercise ->
            val pr = state.personalRecords[exercise.id]
            val unit = if (exercise.trackingType == ExerciseTrackingType.REPS) "reps" else "s"
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditExercise(exercise) }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = exercise.category.displayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val rateUnit = if (exercise.trackingType == ExerciseTrackingType.REPS) "s/rep" else "s/sec"
                    Text(
                        text = "${exercise.targetSets} sets x ${exercise.targetRepsOrSeconds} $unit • Rest ${exercise.restSeconds}s • +${exercise.creditSecondsPerUnit}$rateUnit",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (pr != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val prText = if (exercise.trackingType == ExerciseTrackingType.REPS) {
                            "PR: ${pr.bestSingleSetReps} best set • ${pr.bestTotalReps} best session"
                        } else {
                            "PR: ${pr.longestDurationSeconds}s longest hold"
                        }
                        Text(
                            text = prText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusHealthy
                        )
                    }
                    if (exercise.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = exercise.notes,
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
private fun RoutinesContent(
    state: TrainUiState,
    onNewRoutine: () -> Unit,
    onEditRoutine: (RoutineWithExercises) -> Unit,
    onStartRoutine: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = onNewRoutine,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("New routine")
            }
        }

        if (state.routines.isEmpty()) {
            item {
                Text(
                    text = "No routines yet. Group exercises into an ordered routine to start in one tap.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.routines, key = { it.routine.id }) { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.routine.name, style = MaterialTheme.typography.titleMedium)
                                if (item.routine.notes.isNotBlank()) {
                                    Text(
                                        text = item.routine.notes,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { onEditRoutine(item) }) { Text("Edit") }
                                OutlinedButton(
                                    onClick = { onStartRoutine(item.routine.id) },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Start")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        item.items.forEachIndexed { idx, routineExercise ->
                            val unit = if (routineExercise.exercise.trackingType == ExerciseTrackingType.REPS) {
                                "reps"
                            } else {
                                "s"
                            }
                            Text(
                                text = "${idx + 1}. ${routineExercise.exercise.name} (${routineExercise.effectiveTargetSets} x ${routineExercise.effectiveTargetRepsOrSeconds} $unit)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryContent(
    state: TrainUiState,
    onSetGrouping: (HistoryGrouping) -> Unit,
    onSelectCategory: (ExerciseCategory?) -> Unit,
    onSelectExercise: (Exercise?) -> Unit,
    onEditSession: (WorkoutSessionWithSets) -> Unit
) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.US) }
    val zoneId = remember { ZoneId.systemDefault() }
    val totals = state.historyAggregation.totals

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryGrouping.entries.forEach { grouping ->
                    FilterChip(
                        selected = state.historyGrouping == grouping,
                        onClick = { onSetGrouping(grouping) },
                        label = { Text(if (grouping == HistoryGrouping.DAILY) "Daily" else "Weekly") }
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Filter by category",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = state.historyFilter.category == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("All") }
                    )
                    ExerciseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = state.historyFilter.category == cat,
                            onClick = { onSelectCategory(cat) },
                            label = { Text(cat.displayName) }
                        )
                    }
                }

                Text(
                    text = "Filter by exercise",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = state.historyFilter.exerciseId == null,
                        onClick = { onSelectExercise(null) },
                        label = { Text("All exercises") }
                    )
                    state.exercises.forEach { ex ->
                        FilterChip(
                            selected = state.historyFilter.exerciseId == ex.id,
                            onClick = { onSelectExercise(ex) },
                            label = { Text(ex.name) }
                        )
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TotalStat("SESSIONS", totals.sessionCount.toString())
                    TotalStat("TOTAL REPS", totals.totalReps.toString())
                    if (totals.totalTimedSeconds > 0) {
                        TotalStat("TIMED", "${totals.totalTimedSeconds}s")
                    }
                    TotalStat("DURATION", formatDurationMmSs(totals.totalDurationSeconds))
                }
            }
        }

        if (state.historyAggregation.groups.isEmpty()) {
            item {
                Text(
                    text = "No completed workouts match this view yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            state.historyAggregation.groups.forEach { group ->
                item(key = "header_${group.keyDate}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${group.totals.sessionCount} • ${group.totals.totalReps} reps • ${formatDurationMmSs(group.totals.totalDurationSeconds)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(group.sessions, key = { it.session.id }) { item ->
                    val startTime = Instant.ofEpochMilli(item.session.startedAtEpochMs)
                        .atZone(zoneId)
                        .format(timeFormatter)
                    val summaryByExercise = item.sets
                        .groupBy { it.exerciseName }
                        .entries
                        .joinToString(" • ") { (exName, sets) ->
                            val isTimed = sets.firstOrNull()?.trackingType == ExerciseTrackingType.DURATION_SECONDS
                            val totalVal = sets.sumOf { it.repsOrSeconds }
                            if (isTimed) "$exName ${sets.size}x (${totalVal}s)"
                            else "$exName ${sets.size}x ($totalVal reps)"
                        }

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditSession(item) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(item.session.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "$startTime • ${formatDurationMmSs(item.session.activeDurationSeconds)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = summaryByExercise.ifBlank { "No sets logged" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.session.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.session.notes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TotalStat(label: String, value: String) {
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
