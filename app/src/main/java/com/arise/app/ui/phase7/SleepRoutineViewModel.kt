package com.arise.app.ui.phase7

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.phase7.Phase7Repository
import com.arise.app.data.progress.ProgressRepository
import com.arise.app.domain.model.NotificationPreferences
import com.arise.app.domain.model.SleepLogRecord
import com.arise.app.domain.model.SleepRoutineStep
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class SleepHistoryDay(
    val localDate: String,
    val dayNumberLabel: String,
    val completed: Boolean
)

data class SleepRoutineUiState(
    val todayDate: String = "",
    val doneToday: Boolean = false,
    val steps: List<SleepRoutineStep> = emptyList(),
    val notificationPrefs: NotificationPreferences = NotificationPreferences(),
    val recent14Days: List<SleepHistoryDay> = emptyList(),
    val completedIn14Days: Int = 0
)

@HiltViewModel
class SleepRoutineViewModel @Inject constructor(
    private val phase7Repository: Phase7Repository,
    private val progressRepository: ProgressRepository,
    private val clock: MonotonicClock
) : ViewModel() {

    val uiState: StateFlow<SleepRoutineUiState> = combine(
        phase7Repository.observeSleepRoutineSteps(),
        phase7Repository.observeSleepLogs(),
        progressRepository.observeNotificationPreferences()
    ) { steps, logs, notifPrefs ->
        val today = Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val doneDates = logs.filter { it.completed }.map { it.localDate }.toSet()
        val recentDays = (13 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val key = date.toString()
            SleepHistoryDay(
                localDate = key,
                dayNumberLabel = date.dayOfMonth.toString(),
                completed = key in doneDates
            )
        }

        SleepRoutineUiState(
            todayDate = today.toString(),
            doneToday = today.toString() in doneDates,
            steps = steps,
            notificationPrefs = notifPrefs,
            recent14Days = recentDays,
            completedIn14Days = recentDays.count { it.completed }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SleepRoutineUiState()
    )

    init {
        viewModelScope.launch {
            phase7Repository.ensureDefaultSleepStepsSeeded()
        }
    }

    fun toggleDoneToday(completed: Boolean) {
        viewModelScope.launch {
            val today = uiState.value.todayDate.ifBlank {
                Instant.ofEpochMilli(clock.wallTimeMs())
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .toString()
            }
            phase7Repository.setSleepCompletedForDate(today, completed)
        }
    }

    fun toggleStepToday(stepId: Long, completedToday: Boolean) {
        viewModelScope.launch {
            phase7Repository.toggleSleepStepToday(stepId, completedToday)
        }
    }

    fun addStep(title: String) {
        viewModelScope.launch {
            phase7Repository.addSleepRoutineStep(title)
        }
    }

    fun deleteStep(stepId: Long) {
        viewModelScope.launch {
            phase7Repository.deleteSleepRoutineStep(stepId)
        }
    }

    fun restoreDefaultSteps() {
        viewModelScope.launch {
            phase7Repository.restoreDefaultSleepSteps()
        }
    }

    fun updateSleepSchedule(
        bedtimeEnabled: Boolean,
        bedtimeHour: Int,
        bedtimeMinute: Int,
        wakeEnabled: Boolean,
        wakeHour: Int,
        wakeMinute: Int
    ) {
        viewModelScope.launch {
            val current = progressRepository.getNotificationPreferences()
            progressRepository.updateNotificationPreferences(
                current.copy(
                    bedtimeReminderEnabled = bedtimeEnabled,
                    bedtimeHour = bedtimeHour.coerceIn(0, 23),
                    bedtimeMinute = bedtimeMinute.coerceIn(0, 59),
                    wakeUpReminderEnabled = wakeEnabled,
                    wakeHour = wakeHour.coerceIn(0, 23),
                    wakeMinute = wakeMinute.coerceIn(0, 59)
                )
            )
        }
    }
}
