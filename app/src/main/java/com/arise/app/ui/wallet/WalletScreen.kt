package com.arise.app.ui.wallet

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.ExpirationMode
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.R
import com.arise.app.ui.components.AriseIconActionButton
import com.arise.app.ui.theme.AriseTheme
import com.arise.app.ui.theme.StatusDanger
import com.arise.app.ui.theme.StatusHealthy
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletScreen(
    viewModel: WalletViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.reconcileExpiry()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var showRulesDialog by remember { mutableStateOf(false) }
    var showRatesDialog by remember { mutableStateOf(false) }

    val timeFormatter = remember { DateTimeFormatter.ofPattern("MMM d • h:mm a", Locale.US) }
    val zoneId = remember { ZoneId.systemDefault() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        text = "AVAILABLE BALANCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = CreditFormatters.formatSeconds(state.balanceSeconds),
                        style = MaterialTheme.typography.displayLarge,
                        color = if (state.balanceSeconds <= 0) AriseTheme.colors.warningRed else AriseTheme.colors.workoutLime
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "EARNED TODAY",
                                style = MaterialTheme.typography.labelSmall,
                                color = AriseTheme.colors.secondaryGrey
                            )
                            Text(
                                text = CreditFormatters.formatSeconds(state.earnedTodaySeconds),
                                style = MaterialTheme.typography.titleMedium,
                                color = AriseTheme.colors.workoutLime
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "SPENT TODAY",
                                style = MaterialTheme.typography.labelSmall,
                                color = AriseTheme.colors.secondaryGrey
                            )
                            Text(
                                text = CreditFormatters.formatSeconds(state.spentTodaySeconds),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (state.spentTodaySeconds > 0) AriseTheme.colors.warningRed else MaterialTheme.colorScheme.onSurface
                            )
                        }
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
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Caps & expiry",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val expirySummary = when (state.settings.expirationMode) {
                        ExpirationMode.CAPPED_CARRY_OVER ->
                            "Carry over up to ${state.settings.maxCarryOverSeconds / 60}m"
                        ExpirationMode.MIDNIGHT_RESET ->
                            "Reset to zero at midnight"
                    }
                    val perAppLabel = if (state.settings.perAppDailyCapSeconds > 0) {
                        "${state.settings.perAppDailyCapSeconds / 60}m"
                    } else {
                        "Off"
                    }
                    Text(
                        text = "Workout cap ${state.settings.dailyWorkoutCapSeconds / 60}m • Focus cap ${state.settings.dailyFocusCapSeconds / 60}m • Entertainment ${state.settings.dailyEntertainmentCapSeconds / 60}m • Per-app $perAppLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Expiry: $expirySummary",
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
                            onClick = { showRulesDialog = true }
                        )
                        AriseIconActionButton(
                            label = "Exercise rates",
                            iconRes = R.drawable.ic_nav_train,
                            onClick = { showRatesDialog = true }
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Transaction history (${state.transactions.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (state.transactions.isEmpty()) {
            item {
                Text(
                    text = "No credit transactions yet. Finish a workout in Train to earn your first credits.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.transactions, key = { it.id }) { entry ->
                val timestamp = Instant.ofEpochMilli(entry.createdAtEpochMs)
                    .atZone(zoneId)
                    .format(timeFormatter)
                val amountColor = when {
                    entry.amountSeconds > 0 -> StatusHealthy
                    entry.amountSeconds < 0 -> StatusDanger
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val subLine = buildString {
                    append(timestamp)
                    if (!entry.appLabel.isNullOrBlank()) {
                        append(" • ")
                        append(entry.appLabel)
                    }
                    append(" • Bal ${CreditFormatters.formatSeconds(entry.balanceAfterSeconds)}")
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.activityLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = CreditFormatters.formatSignedDelta(entry.amountSeconds),
                                style = MaterialTheme.typography.titleMedium,
                                color = amountColor
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (entry.note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = entry.note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRulesDialog) {
        WalletRulesDialog(
            initial = state.settings,
            onDismiss = { showRulesDialog = false },
            onSave = { updated ->
                viewModel.updateSettings(updated)
                showRulesDialog = false
            }
        )
    }

    if (showRatesDialog) {
        ConversionRatesDialog(
            exercises = state.exercises,
            onDismiss = { showRatesDialog = false },
            onUpdateRate = viewModel::updateExerciseRate
        )
    }
}

@Composable
fun WalletRulesDialog(
    initial: WalletSettings,
    onDismiss: () -> Unit,
    onSave: (WalletSettings) -> Unit
) {
    var mode by remember(initial) { mutableStateOf(initial.expirationMode) }
    var maxCarryMin by remember(initial) { mutableStateOf((initial.maxCarryOverSeconds / 60).toString()) }
    var workoutCapMin by remember(initial) { mutableStateOf((initial.dailyWorkoutCapSeconds / 60).toString()) }
    var focusCapMin by remember(initial) { mutableStateOf((initial.dailyFocusCapSeconds / 60).toString()) }
    var entertainmentCapMin by remember(initial) {
        mutableStateOf((initial.dailyEntertainmentCapSeconds / 60).toString())
    }
    var perAppCapMin by remember(initial) { mutableStateOf((initial.perAppDailyCapSeconds / 60).toString()) }
    var overrideLimitText by remember(initial) { mutableStateOf(initial.dailyOverrideLimit.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Caps & expiry rules") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Expiration mode", style = MaterialTheme.typography.labelSmall)
                ExpirationMode.entries.forEach { option ->
                    FilterChip(
                        selected = mode == option,
                        onClick = { mode = option },
                        label = { Text(option.displayName) }
                    )
                }

                if (mode == ExpirationMode.CAPPED_CARRY_OVER) {
                    OutlinedTextField(
                        value = maxCarryMin,
                        onValueChange = { maxCarryMin = it.filter(Char::isDigit) },
                        label = { Text("Max carry-over balance (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = workoutCapMin,
                    onValueChange = { workoutCapMin = it.filter(Char::isDigit) },
                    label = { Text("Daily workout earn cap (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = focusCapMin,
                    onValueChange = { focusCapMin = it.filter(Char::isDigit) },
                    label = { Text("Daily focus earn cap (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = entertainmentCapMin,
                    onValueChange = { entertainmentCapMin = it.filter(Char::isDigit) },
                    label = { Text("Daily entertainment cap (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = perAppCapMin,
                    onValueChange = { perAppCapMin = it.filter(Char::isDigit) },
                    label = { Text("Per-app daily cap (min, 0 = off)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = overrideLimitText,
                    onValueChange = { overrideLimitText = it.filter(Char::isDigit) },
                    label = { Text("Daily manual override limit") },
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
                        initial.copy(
                            expirationMode = mode,
                            maxCarryOverSeconds = ((maxCarryMin.toIntOrNull() ?: 120).coerceAtLeast(0)) * 60,
                            dailyWorkoutCapSeconds = ((workoutCapMin.toIntOrNull() ?: 90).coerceAtLeast(1)) * 60,
                            dailyFocusCapSeconds = ((focusCapMin.toIntOrNull() ?: 60).coerceAtLeast(1)) * 60,
                            dailyEntertainmentCapSeconds = ((entertainmentCapMin.toIntOrNull() ?: 150).coerceAtLeast(1)) * 60,
                            perAppDailyCapSeconds = ((perAppCapMin.toIntOrNull() ?: 0).coerceAtLeast(0)) * 60,
                            dailyOverrideLimit = (overrideLimitText.toIntOrNull() ?: 2).coerceIn(0, 10)
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ConversionRatesDialog(
    exercises: List<Exercise>,
    onDismiss: () -> Unit,
    onUpdateRate: (Exercise, Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exercise conversion rates") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(exercises, key = { it.id }) { exercise ->
                    val unit = if (exercise.trackingType == ExerciseTrackingType.REPS) "rep" else "sec"
                    val step = if (exercise.trackingType == ExerciseTrackingType.REPS) 5 else 1
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exercise.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = "${exercise.creditSecondsPerUnit}s per $unit",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        onUpdateRate(
                                            exercise,
                                            (exercise.creditSecondsPerUnit - step).coerceAtLeast(0)
                                        )
                                    }
                                ) { Text("-$step") }
                                TextButton(
                                    onClick = {
                                        onUpdateRate(exercise, exercise.creditSecondsPerUnit + step)
                                    }
                                ) { Text("+$step") }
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
