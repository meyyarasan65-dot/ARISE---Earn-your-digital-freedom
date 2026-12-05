package com.arise.app.ui.phase7

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.data.phase7.Phase7Repository
import com.arise.app.domain.model.Goal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class GoalFilter(val label: String) {
    ACTIVE("Active"),
    COMPLETED("Completed"),
    ALL("All")
}

data class GoalsUiState(
    val filter: GoalFilter = GoalFilter.ACTIVE,
    val goals: List<Goal> = emptyList(),
    val activeCount: Int = 0,
    val completedCount: Int = 0
)

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val phase7Repository: Phase7Repository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(GoalFilter.ACTIVE)

    val uiState: StateFlow<GoalsUiState> = combine(
        phase7Repository.observeGoals(),
        filterFlow
    ) { allGoals, filter ->
        val visible = when (filter) {
            GoalFilter.ACTIVE -> allGoals.filter { !it.isCompleted }
            GoalFilter.COMPLETED -> allGoals.filter { it.isCompleted }
            GoalFilter.ALL -> allGoals
        }
        GoalsUiState(
            filter = filter,
            goals = visible,
            activeCount = allGoals.count { !it.isCompleted },
            completedCount = allGoals.count { it.isCompleted }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GoalsUiState()
    )

    fun selectFilter(filter: GoalFilter) {
        filterFlow.value = filter
    }

    fun saveGoal(
        goalId: Long,
        title: String,
        description: String,
        category: String,
        targetDate: String?,
        milestoneTitles: List<String>
    ) {
        viewModelScope.launch {
            phase7Repository.saveGoal(goalId, title, description, category, targetDate, milestoneTitles)
        }
    }

    fun toggleMilestone(milestoneId: Long) {
        viewModelScope.launch {
            phase7Repository.toggleMilestone(milestoneId)
        }
    }

    fun toggleGoalCompleted(goalId: Long) {
        viewModelScope.launch {
            phase7Repository.toggleGoalCompleted(goalId)
        }
    }

    fun deleteGoal(goalId: Long) {
        viewModelScope.launch {
            phase7Repository.deleteGoal(goalId)
        }
    }
}
