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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arise.app.domain.model.Goal
import com.arise.app.ui.animation.gamification.ProgressRing
import com.arise.app.ui.components.AnimatedProgressTrack
import com.arise.app.ui.theme.AriseTheme
import com.arise.app.ui.theme.StatusDanger

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalsScreen(
    onBack: () -> Unit,
    viewModel: GoalsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<Goal?>(null) }
    var deletingGoal by remember { mutableStateOf<Goal?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Phase7ScreenHeader(
                eyebrow = "GOALS & MILESTONES",
                title = "Long-Term Targets",
                subtitle = "${state.activeCount} active • ${state.completedCount} completed",
                onBack = onBack
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = state.filter == filter,
                            onClick = { viewModel.selectFilter(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                }
                Button(onClick = { showCreateDialog = true }) {
                    Text("New goal")
                }
            }
        }

        if (state.goals.isEmpty()) {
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
                        Text("No goals in this view", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Tap 'New goal' to break a big target into concrete milestones.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.goals, key = { it.id }) { goal ->
                GoalCard(
                    goal = goal,
                    onToggleMilestone = viewModel::toggleMilestone,
                    onToggleGoalDone = { viewModel.toggleGoalCompleted(goal.id) },
                    onEdit = { editingGoal = goal },
                    onDelete = { deletingGoal = goal }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showCreateDialog) {
        GoalEditorDialog(
            initial = null,
            onDismiss = { showCreateDialog = false },
            onSave = { title, desc, category, targetDate, milestones ->
                viewModel.saveGoal(0L, title, desc, category, targetDate, milestones)
                showCreateDialog = false
            }
        )
    }

    editingGoal?.let { target ->
        GoalEditorDialog(
            initial = target,
            onDismiss = { editingGoal = null },
            onSave = { title, desc, category, targetDate, milestones ->
                viewModel.saveGoal(target.id, title, desc, category, targetDate, milestones)
                editingGoal = null
            }
        )
    }

    deletingGoal?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingGoal = null },
            title = { Text("Delete goal?") },
            text = { Text("Remove \"${target.title}\" and all its milestones?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGoal(target.id)
                        deletingGoal = null
                    }
                ) {
                    Text("Delete", color = StatusDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingGoal = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GoalCard(
    goal: Goal,
    onToggleMilestone: (Long) -> Unit,
    onToggleGoalDone: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = AriseTheme.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (goal.isCompleted) colors.xpViolet else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.animateContentSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = buildString {
                            append(goal.category.uppercase())
                            if (!goal.targetDate.isNullOrBlank()) {
                                append(" • TARGET ${goal.targetDate}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (goal.isCompleted) colors.xpViolet else colors.secondaryGrey
                    )
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (goal.isCompleted) TextDecoration.LineThrough else null
                    )
                }
                if (goal.milestones.isNotEmpty()) {
                    ProgressRing(
                        progress = goal.progressFraction,
                        label = "GOAL",
                        size = 64.dp,
                        ringColor = if (goal.isCompleted) colors.workoutLime else colors.xpViolet
                    )
                }
                Row {
                    TextButton(onClick = onEdit) { Text("Edit") }
                    TextButton(onClick = onDelete) { Text("Delete", color = StatusDanger) }
                }
            }

            if (goal.description.isNotBlank()) {
                Text(
                    text = goal.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (goal.milestones.isNotEmpty()) {
                AnimatedProgressTrack(
                    progress = goal.progressFraction,
                    color = if (goal.isCompleted) colors.workoutLime else colors.xpViolet
                )
                Text(
                    text = "${goal.completedMilestonesCount} of ${goal.milestones.size} milestones completed (${(goal.progressFraction * 100).toInt()}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                goal.milestones.forEach { milestone ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleMilestone(milestone.id) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = milestone.isCompleted,
                            onCheckedChange = { onToggleMilestone(milestone.id) }
                        )
                        Text(
                            text = milestone.title,
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (milestone.isCompleted) TextDecoration.LineThrough else null,
                            color = if (milestone.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onToggleGoalDone,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (goal.isCompleted) "Reopen goal" else "Mark goal completed")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalEditorDialog(
    initial: Goal?,
    onDismiss: () -> Unit,
    onSave: (title: String, desc: String, category: String, targetDate: String?, milestones: List<String>) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember(initial) { mutableStateOf(initial?.category ?: "Discipline") }
    var targetDate by remember(initial) { mutableStateOf(initial?.targetDate.orEmpty()) }
    var draftMilestone by remember { mutableStateOf("") }
    val milestones = remember(initial) {
        mutableStateListOf<String>().apply {
            initial?.milestones?.forEach { add(it.title) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New goal" else "Edit goal") },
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
                    label = { Text("Goal title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Why it matters (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Discipline", "Training", "Study", "Career").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target date YYYY-MM-DD (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Milestones", style = MaterialTheme.typography.labelSmall)
                milestones.forEachIndexed { index, m ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}. $m",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { milestones.removeAt(index) }) {
                            Text("Remove", color = StatusDanger)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draftMilestone,
                        onValueChange = { draftMilestone = it },
                        label = { Text("Add milestone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = draftMilestone.trim()
                            if (clean.isNotEmpty()) {
                                milestones.add(clean)
                                draftMilestone = ""
                            }
                        },
                        enabled = draftMilestone.isNotBlank()
                    ) { Text("+") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trailing = draftMilestone.trim()
                    if (trailing.isNotEmpty()) {
                        milestones.add(trailing)
                    }
                    onSave(title, description, category, targetDate.trim().ifBlank { null }, milestones.toList())
                },
                enabled = title.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
