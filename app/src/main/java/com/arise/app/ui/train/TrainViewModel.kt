package com.arise.app.ui.train

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.training.EditableWorkoutSetInput
import com.arise.app.data.training.ExerciseRepository
import com.arise.app.data.training.RoutineExerciseInput
import com.arise.app.data.training.RoutineRepository
import com.arise.app.data.training.WorkoutRepository
import com.arise.app.data.wallet.WalletRepository
import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.PersonalRecord
import com.arise.app.domain.model.Routine
import com.arise.app.domain.model.RoutineWithExercises
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.training.HistoryAggregationResult
import com.arise.app.domain.training.HistoryFilter
import com.arise.app.domain.training.HistoryGrouping
import com.arise.app.domain.training.MuscleGroupStatusCalculator
import com.arise.app.domain.training.MuscleGroupTrainingStatus
import com.arise.app.domain.training.WorkoutHistoryAggregator
import com.arise.app.domain.wallet.WorkoutRewardResult
import com.arise.app.service.timer.RestTimerController
import com.arise.app.service.timer.RestTimerState
import com.arise.app.ui.animation.AnimationController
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

enum class TrainSubTab(val label: String) {
    OVERVIEW("Overview"),
    EXERCISES("Exercises"),
    ROUTINES("Routines"),
    HISTORY("History")
}

data class TrainUiState(
    val selectedSubTab: TrainSubTab = TrainSubTab.OVERVIEW,
    val isWorkoutScreenOpen: Boolean = false,
    val exercises: List<Exercise> = emptyList(),
    val personalRecords: Map<Long, PersonalRecord> = emptyMap(),
    val routines: List<RoutineWithExercises> = emptyList(),
    val activeSession: WorkoutSessionWithSets? = null,
    val activeRoutine: RoutineWithExercises? = null,
    val completedSessions: List<WorkoutSessionWithSets> = emptyList(),
    val historyGrouping: HistoryGrouping = HistoryGrouping.DAILY,
    val historyFilter: HistoryFilter = HistoryFilter(),
    val historyAggregation: HistoryAggregationResult = HistoryAggregationResult(
        totals = com.arise.app.domain.training.HistoryTotals(),
        groups = emptyList()
    ),
    val muscleGroupStatuses: List<MuscleGroupTrainingStatus> = emptyList(),
    val restTimerState: RestTimerState = RestTimerState(),
    val pendingRewardConfirmation: WorkoutRewardResult? = null
)

@HiltViewModel
class TrainViewModel @Inject constructor(
    private val exerciseRepository: ExerciseRepository,
    private val routineRepository: RoutineRepository,
    private val workoutRepository: WorkoutRepository,
    private val walletRepository: WalletRepository,
    private val restTimerController: RestTimerController,
    private val animationController: AnimationController,
    val clock: MonotonicClock
) : ViewModel() {

    private val selectedSubTabFlow = MutableStateFlow(TrainSubTab.OVERVIEW)
    private val workoutScreenOpenFlow = MutableStateFlow(false)
    private val historyGroupingFlow = MutableStateFlow(HistoryGrouping.DAILY)
    private val historyFilterFlow = MutableStateFlow(HistoryFilter())
    private val pendingRewardFlow = MutableStateFlow<WorkoutRewardResult?>(null)

    private val coreDataFlow = combine(
        exerciseRepository.observeExercises(),
        exerciseRepository.observePersonalRecords(),
        routineRepository.observeRoutines(),
        workoutRepository.observeActiveSession(),
        workoutRepository.observeCompletedSessions()
    ) { exercises, prs, routines, activeSession, completedSessions ->
        CoreTrainingSnapshot(
            exercises = exercises,
            personalRecords = prs,
            routines = routines,
            activeSession = activeSession,
            completedSessions = completedSessions
        )
    }

    val uiState: StateFlow<TrainUiState> = combine(
        coreDataFlow,
        selectedSubTabFlow,
        workoutScreenOpenFlow,
        historyGroupingFlow,
        historyFilterFlow,
        restTimerController.state,
        pendingRewardFlow
    ) { values ->
        val core = values[0] as CoreTrainingSnapshot
        val subTab = values[1] as TrainSubTab
        val workoutOpen = values[2] as Boolean
        val grouping = values[3] as HistoryGrouping
        val filter = values[4] as HistoryFilter
        val restTimer = values[5] as RestTimerState
        val pendingReward = values[6] as WorkoutRewardResult?

        val today = Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        val historyResult = WorkoutHistoryAggregator.aggregate(
            completedSessions = core.completedSessions,
            grouping = grouping,
            filter = filter,
            today = today
        )
        val muscleStatuses = MuscleGroupStatusCalculator.calculate(
            completedSessions = core.completedSessions,
            today = today
        )
        val activeRoutine = core.activeSession?.session?.routineId?.let { rId ->
            core.routines.firstOrNull { it.routine.id == rId }
        }

        TrainUiState(
            selectedSubTab = subTab,
            isWorkoutScreenOpen = workoutOpen && core.activeSession != null,
            exercises = core.exercises,
            personalRecords = core.personalRecords,
            routines = core.routines,
            activeSession = core.activeSession,
            activeRoutine = activeRoutine,
            completedSessions = core.completedSessions,
            historyGrouping = grouping,
            historyFilter = filter,
            historyAggregation = historyResult,
            muscleGroupStatuses = muscleStatuses,
            restTimerState = restTimer,
            pendingRewardConfirmation = pendingReward
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrainUiState()
    )

    init {
        viewModelScope.launch {
            exerciseRepository.ensureSeeded()
        }
    }

    fun selectSubTab(tab: TrainSubTab) {
        selectedSubTabFlow.value = tab
    }

    fun openActiveWorkoutScreen() {
        if (uiState.value.activeSession != null) {
            workoutScreenOpenFlow.value = true
        }
    }

    fun closeActiveWorkoutScreen() {
        workoutScreenOpenFlow.value = false
    }

    fun saveExercise(exercise: Exercise) {
        viewModelScope.launch {
            exerciseRepository.saveExercise(exercise)
        }
    }

    fun deleteExercise(exerciseId: Long) {
        viewModelScope.launch {
            exerciseRepository.deleteExercise(exerciseId)
        }
    }

    fun saveRoutine(routine: Routine, items: List<RoutineExerciseInput>) {
        viewModelScope.launch {
            routineRepository.saveRoutine(routine, items)
        }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch {
            routineRepository.deleteRoutine(routineId)
        }
    }

    fun startEmptyWorkout() {
        viewModelScope.launch {
            workoutRepository.startEmptyWorkout()
            workoutScreenOpenFlow.value = true
        }
    }

    fun startRoutineWorkout(routineId: Long) {
        viewModelScope.launch {
            workoutRepository.startRoutineWorkout(routineId)
            workoutScreenOpenFlow.value = true
        }
    }

    fun pauseWorkout() {
        val id = uiState.value.activeSession?.session?.id ?: return
        viewModelScope.launch {
            workoutRepository.pauseSession(id)
        }
    }

    fun resumeWorkout() {
        val id = uiState.value.activeSession?.session?.id ?: return
        viewModelScope.launch {
            workoutRepository.resumeSession(id)
        }
    }

    fun logSet(
        exercise: Exercise,
        repsOrSeconds: Int,
        restDurationSeconds: Int,
        nextExerciseName: String?
    ) {
        val sessionId = uiState.value.activeSession?.session?.id ?: return
        viewModelScope.launch {
            workoutRepository.logSet(sessionId, exercise, repsOrSeconds)
            if (restTimerController.state.value.autoStartAfterSet) {
                restTimerController.start(
                    durationSeconds = restDurationSeconds,
                    nextExerciseName = nextExerciseName
                )
            } else {
                restTimerController.updateNextExerciseName(nextExerciseName)
            }
        }
    }

    fun updateActiveSet(setId: Long, repsOrSeconds: Int) {
        viewModelScope.launch {
            workoutRepository.updateActiveSet(setId, repsOrSeconds)
        }
    }

    fun deleteActiveSet(setId: Long) {
        viewModelScope.launch {
            workoutRepository.deleteActiveSet(setId)
        }
    }

    fun finishWorkout(notes: String) {
        val active = uiState.value.activeSession ?: return
        val sessionId = active.session.id
        viewModelScope.launch {
            val prevBalanceSec = walletRepository.getBalanceSeconds()
            val finished = workoutRepository.finishSession(sessionId, notes)
            if (finished) {
                restTimerController.skip()
                workoutScreenOpenFlow.value = false
                val reward = walletRepository.awardWorkoutReward(sessionId)
                val xpEstimate = 100 + active.sets.size * 5
                animationController.triggerWorkoutComplete(
                    title = active.session.title,
                    xpGained = xpEstimate,
                    progressAfter = 0.8f
                )
                if (reward != null && reward.creditedSeconds > 0) {
                    if (reward.creditedSeconds >= 60) {
                        animationController.triggerCreditsEarned(
                            minutesEarned = reward.creditedSeconds / 60,
                            previousBalanceMinutes = prevBalanceSec / 60,
                            newBalanceMinutes = reward.newBalanceSeconds / 60
                        )
                    }
                    if (prevBalanceSec <= 0 && reward.newBalanceSeconds > 0) {
                        animationController.triggerAppUnlocked("Restricted Apps")
                    }
                }
                if (reward != null && reward.lines.isNotEmpty()) {
                    pendingRewardFlow.value = reward
                } else {
                    selectedSubTabFlow.value = TrainSubTab.HISTORY
                }
            }
        }
    }

    fun dismissRewardConfirmation() {
        pendingRewardFlow.value = null
        selectedSubTabFlow.value = TrainSubTab.HISTORY
    }

    fun cancelWorkout() {
        val sessionId = uiState.value.activeSession?.session?.id ?: return
        viewModelScope.launch {
            workoutRepository.cancelSession(sessionId)
            restTimerController.skip()
            workoutScreenOpenFlow.value = false
        }
    }

    fun startRestTimer(durationSeconds: Int, nextExerciseName: String?) {
        restTimerController.start(durationSeconds, nextExerciseName)
    }

    fun pauseRestTimer() {
        restTimerController.pause()
    }

    fun resumeRestTimer() {
        restTimerController.resume()
    }

    fun resetRestTimer(nextExerciseName: String? = null) {
        restTimerController.reset(nextExerciseName)
    }

    fun addRestSeconds(delta: Int = 15) {
        restTimerController.addSeconds(delta)
    }

    fun skipRestTimer() {
        restTimerController.skip()
    }

    fun dismissRestCompleted() {
        restTimerController.dismissCompleted()
    }

    fun setDefaultRestSeconds(seconds: Int) {
        restTimerController.setDefaultRestSeconds(seconds)
    }

    fun setAutoStartRest(enabled: Boolean) {
        restTimerController.setAutoStartAfterSet(enabled)
    }

    fun reconcileRestTimer() {
        restTimerController.reconcileIfExpired()
    }

    fun setHistoryGrouping(grouping: HistoryGrouping) {
        historyGroupingFlow.value = grouping
    }

    fun setHistoryCategoryFilter(category: ExerciseCategory?) {
        val current = historyFilterFlow.value
        historyFilterFlow.value = current.copy(category = category)
    }

    fun setHistoryExerciseFilter(exercise: Exercise?) {
        val current = historyFilterFlow.value
        historyFilterFlow.value = current.copy(
            exerciseId = exercise?.id,
            exerciseName = exercise?.name
        )
    }

    fun updatePastSession(
        sessionId: Long,
        title: String,
        startedAtEpochMs: Long,
        activeDurationSeconds: Int,
        notes: String,
        editedSets: List<EditableWorkoutSetInput>
    ) {
        viewModelScope.launch {
            workoutRepository.updatePastSession(
                sessionId = sessionId,
                title = title,
                startedAtEpochMs = startedAtEpochMs,
                activeDurationSeconds = activeDurationSeconds,
                notes = notes,
                editedSets = editedSets
            )
        }
    }

    fun deletePastSession(sessionId: Long) {
        viewModelScope.launch {
            workoutRepository.deleteCompletedSession(sessionId)
        }
    }

    private data class CoreTrainingSnapshot(
        val exercises: List<Exercise>,
        val personalRecords: Map<Long, PersonalRecord>,
        val routines: List<RoutineWithExercises>,
        val activeSession: WorkoutSessionWithSets?,
        val completedSessions: List<WorkoutSessionWithSets>
    )
}
