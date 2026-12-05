package com.arise.app.ui.phase7

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arise.app.domain.analytics.AnalyticsSnapshot
import com.arise.app.domain.wallet.CreditFormatters
import com.arise.app.ui.components.AppIconImage
import com.arise.app.ui.theme.StatusDanger
import com.arise.app.ui.theme.StatusHealthy
import com.arise.app.ui.theme.StatusWarning
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AnalyticsScreen(
    onBack: () -> Unit,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Phase7ScreenHeader(
                eyebrow = "ON-DEMAND ANALYTICS",
                title = "Trends & Usage",
                subtitle = "Calculated only on request for zero background battery overhead.",
                onBack = onBack
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 30).forEach { days ->
                        FilterChip(
                            selected = state.windowDays == days,
                            onClick = { viewModel.selectWindow(days) },
                            label = { Text("Last ${days}d") }
                        )
                    }
                }
                OutlinedButton(onClick = viewModel::refresh) {
                    Text("Refresh")
                }
            }
        }

        val snapshot = state.snapshot
        if (state.isLoading && snapshot == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (snapshot != null) {
            item { WorkoutsAnalyticsCard(snapshot) }
            item { FocusHoursAnalyticsCard(snapshot) }
            item { CreditsAnalyticsCard(snapshot) }
            item { AppUsageAnalyticsCard(snapshot) }
            item { DailyScoreTrendCard(snapshot) }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun WorkoutsAnalyticsCard(snapshot: AnalyticsSnapshot) {
    val weekFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    val maxWorkouts = (snapshot.weeklyWorkouts.maxOfOrNull { it.workoutCount } ?: 1).coerceAtLeast(1)

    AnalyticsCard(title = "WORKOUTS PER WEEK") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AnalyticsMetric("In ${snapshot.windowDays}d window", snapshot.totalWorkoutsInWindow.toString())
            AnalyticsMetric(
                "Avg / week",
                String.format(Locale.US, "%.1f", snapshot.averageWorkoutsPerWeek)
            )
        }
        snapshot.weeklyWorkouts.forEach { bucket ->
            val fraction = (bucket.workoutCount.toFloat() / maxWorkouts.toFloat()).coerceIn(0f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Week of ${bucket.weekStartDate.format(weekFormatter)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${bucket.workoutCount} sessions • ${bucket.totalDurationSeconds / 60}m",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = StatusHealthy,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FocusHoursAnalyticsCard(snapshot: AnalyticsSnapshot) {
    val hours = snapshot.totalFocusSecondsInWindow / 3600f
    val maxSubjectSec = (snapshot.focusBySubject.maxOfOrNull { it.totalSeconds } ?: 1).coerceAtLeast(1)

    AnalyticsCard(title = "FOCUS HOURS (${snapshot.windowDays}D)") {
        Text(
            text = String.format(Locale.US, "%.1f hours (%d min)", hours, snapshot.totalFocusSecondsInWindow / 60),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (snapshot.focusBySubject.isEmpty()) {
            Text(
                text = "No completed focus sessions in this window.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            snapshot.focusBySubject.forEach { stat ->
                val fraction = (stat.totalSeconds.toFloat() / maxSubjectSec.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stat.subject, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${stat.totalSeconds / 60}m (${stat.sessionCount} sessions)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditsAnalyticsCard(snapshot: AnalyticsSnapshot) {
    val maxDay = (snapshot.dailyCredits.maxOfOrNull { maxOf(it.earnedSeconds, it.spentSeconds) } ?: 1)
        .coerceAtLeast(1)
    val recentPoints = snapshot.dailyCredits.takeLast(7)

    AnalyticsCard(title = "CREDITS EARNED VS SPENT (${snapshot.windowDays}D)") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AnalyticsMetric(
                "Earned",
                CreditFormatters.formatSeconds(snapshot.totalCreditsEarnedSeconds),
                StatusHealthy
            )
            AnalyticsMetric(
                "Spent",
                CreditFormatters.formatSeconds(snapshot.totalCreditsSpentSeconds),
                StatusWarning
            )
            AnalyticsMetric(
                "Expired",
                CreditFormatters.formatSeconds(snapshot.totalCreditsExpiredSeconds),
                StatusDanger
            )
        }
        Text(
            text = "Recent 7 days (green = earned, amber = spent)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        recentPoints.forEach { pt ->
            val earnedFraction = (pt.earnedSeconds.toFloat() / maxDay.toFloat()).coerceIn(0f, 1f)
            val spentFraction = (pt.spentSeconds.toFloat() / maxDay.toFloat()).coerceIn(0f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(pt.localDate.takeLast(5), style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "+${pt.earnedSeconds / 60}m / -${pt.spentSeconds / 60}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { earnedFraction },
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp),
                        color = StatusHealthy,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    LinearProgressIndicator(
                        progress = { spentFraction },
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp),
                        color = StatusWarning,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AppUsageAnalyticsCard(snapshot: AnalyticsSnapshot) {
    AnalyticsCard(title = "APP USAGE (${snapshot.windowDays}D)") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AnalyticsMetric("Total tracked", CreditFormatters.formatSeconds(snapshot.totalAppUsageSeconds))
            AnalyticsMetric("Daily average", CreditFormatters.formatSeconds(snapshot.averageDailyAppUsageSeconds))
        }
        if (snapshot.topAppUsage.isEmpty()) {
            Text(
                text = "No restricted app usage recorded in this window.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            snapshot.topAppUsage.take(6).forEach { app ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppIconImage(packageName = app.packageName, appLabel = app.appLabel, size = 26.dp)
                        Text(app.appLabel, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = "${CreditFormatters.formatSeconds(app.totalForegroundSeconds)} • ${app.totalLaunches}x",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyScoreTrendCard(snapshot: AnalyticsSnapshot) {
    val visibleDays = snapshot.dailyScoreTrend.takeLast(14)

    AnalyticsCard(title = "DAILY SCORE TREND (${snapshot.windowDays}D AVG: ${snapshot.averageDailyScore}/100)") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            visibleDays.forEach { day ->
                val barHeightDp = (day.totalScore.coerceIn(0, 100) * 0.64f).dp.coerceAtLeast(4.dp)
                val barColor = when {
                    day.totalScore >= 75 -> StatusHealthy
                    day.totalScore >= 50 -> StatusWarning
                    else -> MaterialTheme.colorScheme.outline
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .height(barHeightDp)
                            .background(barColor, RoundedCornerShape(3.dp))
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = day.localDate.takeLast(2),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        val latest = snapshot.dailyScoreTrend.lastOrNull()
        if (latest != null) {
            Text(
                text = "Today (${latest.localDate}): ${latest.totalScore}/100 — Workout ${latest.workoutOrRestPoints}, Focus ${latest.focusOrStudyPoints}, Priorities ${latest.threePrioritiesPoints}, Sleep ${latest.sleepRoutinePoints}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AnalyticsCard(
    title: String,
    content: @Composable () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall)
            content()
        }
    }
}

@Composable
private fun AnalyticsMetric(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = valueColor
        )
    }
}
