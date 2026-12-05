package com.arise.app.ui.phase7

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.phase7.Phase7Repository
import com.arise.app.domain.model.DailyReflection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class ReflectionJournalUiState(
    val todayDate: String = "",
    val query: String = "",
    val entries: List<DailyReflection> = emptyList(),
    val todayHasEntry: Boolean = false
)

@HiltViewModel
class ReflectionJournalViewModel @Inject constructor(
    private val phase7Repository: Phase7Repository,
    private val clock: MonotonicClock
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")

    val uiState: StateFlow<ReflectionJournalUiState> = combine(
        phase7Repository.observeReflections(),
        queryFlow
    ) { allEntries, query ->
        val today = Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
        val needle = query.trim().lowercase()
        val filtered = if (needle.isEmpty()) {
            allEntries
        } else {
            allEntries.filter {
                it.content.lowercase().contains(needle) || it.localDate.contains(needle)
            }
        }
        ReflectionJournalUiState(
            todayDate = today,
            query = query,
            entries = filtered,
            todayHasEntry = allEntries.any { it.localDate == today }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReflectionJournalUiState()
    )

    fun updateQuery(query: String) {
        queryFlow.value = query
    }

    fun saveReflection(localDate: String, content: String) {
        viewModelScope.launch {
            phase7Repository.saveReflection(localDate, content)
        }
    }

    fun deleteReflection(localDate: String) {
        viewModelScope.launch {
            phase7Repository.deleteReflection(localDate)
        }
    }
}
