package com.arise.app.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arise.app.domain.blocker.BlockReason
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.ui.theme.StatusDanger

@Composable
fun BlockScreenContent(
    blockedAppName: String,
    balanceSeconds: Int,
    blockReason: BlockReason = BlockReason.ZERO_BALANCE,
    overridesUsedToday: Int = 0,
    dailyOverrideLimit: Int = 2,
    overrideError: String? = null,
    isSubmittingOverride: Boolean = false,
    studyTaskLabel: String? = null,
    onStartWorkout: () -> Unit,
    onStartFocus: () -> Unit,
    onLeaveApp: () -> Unit,
    onSubmitOverride: (durationSeconds: Int, reason: String) -> Unit = { _, _ -> }
) {
    val formattedBalance = CreditFormatters.formatSeconds(balanceSeconds)
    var showOverrideForm by remember { mutableStateOf(false) }
    var selectedDurationMin by remember { mutableIntStateOf(5) }
    var overrideReason by remember { mutableStateOf("") }

    val reasonLine = when (blockReason) {
        BlockReason.STUDY_MODE_ACTIVE ->
            if (!studyTaskLabel.isNullOrBlank()) {
                "Study mode active: $studyTaskLabel"
            } else {
                "Study mode is active until your focus session finishes."
            }
        BlockReason.PER_APP_CAP_REACHED ->
            "$blockedAppName reached its daily limit."
        BlockReason.DAILY_ENTERTAINMENT_CAP_REACHED ->
            "Daily entertainment allowance is exhausted."
        BlockReason.ZERO_BALANCE, BlockReason.NONE ->
            "Earn credits through movement or focused work to unlock this app."
    }

    val overridesRemaining = (dailyOverrideLimit - overridesUsedToday).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
            Text(
                text = "ARISE",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "EARN YOUR DIGITAL FREEDOM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = formattedBalance,
                style = MaterialTheme.typography.displayLarge,
                color = if (balanceSeconds < 0) StatusDanger else MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "CREDITS AVAILABLE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "$blockedAppName is paused.",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = reasonLine,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = onStartWorkout,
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
                    text = "Start workout",
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onStartFocus,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Start focus session",
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = onLeaveApp) {
                Text(
                    text = "Leave $blockedAppName",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (blockReason != BlockReason.STUDY_MODE_ACTIVE) {
                if (!showOverrideForm) {
                    TextButton(
                        enabled = overridesRemaining > 0,
                        onClick = { showOverrideForm = true }
                    ) {
                        Text(
                            text = if (overridesRemaining > 0) {
                                "Manual override ($overridesRemaining left today)"
                            } else {
                                "Daily override limit reached ($overridesUsedToday/$dailyOverrideLimit)"
                            },
                            color = if (overridesRemaining > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Manual override ($overridesRemaining of $dailyOverrideLimit left)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Override time is deducted from your future credits.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 10, 15).forEach { mins ->
                                    FilterChip(
                                        selected = selectedDurationMin == mins,
                                        onClick = { selectedDurationMin = mins },
                                        label = { Text("${mins}m") }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = overrideReason,
                                onValueChange = { overrideReason = it },
                                label = { Text("Reason (required)") },
                                singleLine = false,
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!overrideError.isNullOrBlank()) {
                                Text(
                                    text = overrideError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StatusDanger
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showOverrideForm = false },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Cancel")
                                }
                                Button(
                                    enabled = !isSubmittingOverride && overrideReason.isNotBlank() && overridesRemaining > 0,
                                    onClick = {
                                        onSubmitOverride(selectedDurationMin * 60, overrideReason)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        if (isSubmittingOverride) "Unlocking..."
                                        else "Unlock ${selectedDurationMin}m"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
