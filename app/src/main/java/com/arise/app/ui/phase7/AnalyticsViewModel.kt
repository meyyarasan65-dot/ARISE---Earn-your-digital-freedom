package com.arise.app.ui.phase7

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.data.phase7.Phase7Repository
import com.arise.app.domain.analytics.AnalyticsSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AnalyticsUiState(
    val windowDays: Int = 7,
    val isLoading: Boolean = true,
    val snapshot: AnalyticsSnapshot? = null
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val phase7Repository: Phase7Repository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        load(7)
    }

    fun selectWindow(windowDays: Int) {
        load(windowDays)
    }

    fun refresh() {
        load(_uiState.value.windowDays)
    }

    private fun load(windowDays: Int) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(windowDays = windowDays, isLoading = true)
            val result = phase7Repository.loadAnalyticsSnapshot(windowDays)
            _uiState.value = AnalyticsUiState(
                windowDays = windowDays,
                isLoading = false,
                snapshot = result
            )
        }
    }
}
