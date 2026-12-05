package com.arise.app.ui.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.data.training.ExerciseRepository
import com.arise.app.data.wallet.WalletRepository
import com.arise.app.domain.model.CreditLedgerEntry
import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.WalletSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WalletUiState(
    val balanceSeconds: Int = 0,
    val earnedTodaySeconds: Int = 0,
    val spentTodaySeconds: Int = 0,
    val settings: WalletSettings = WalletSettings(),
    val transactions: List<CreditLedgerEntry> = emptyList(),
    val exercises: List<Exercise> = emptyList()
)

@HiltViewModel
class WalletViewModel @Inject constructor(
    private val walletRepository: WalletRepository,
    private val exerciseRepository: ExerciseRepository
) : ViewModel() {

    val uiState: StateFlow<WalletUiState> = combine(
        walletRepository.observeBalanceSeconds(),
        walletRepository.observeEarnedTodaySeconds(),
        walletRepository.observeSpentTodaySeconds(),
        walletRepository.observeSettings(),
        walletRepository.observeLedgerEntries(),
        exerciseRepository.observeExercises()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        WalletUiState(
            balanceSeconds = values[0] as Int,
            earnedTodaySeconds = values[1] as Int,
            spentTodaySeconds = values[2] as Int,
            settings = values[3] as WalletSettings,
            transactions = values[4] as List<CreditLedgerEntry>,
            exercises = values[5] as List<Exercise>
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WalletUiState()
    )

    init {
        viewModelScope.launch {
            exerciseRepository.ensureSeeded()
            walletRepository.reconcileExpiryIfNeeded()
        }
    }

    fun reconcileExpiry() {
        viewModelScope.launch {
            walletRepository.reconcileExpiryIfNeeded()
        }
    }

    fun updateSettings(settings: WalletSettings) {
        viewModelScope.launch {
            walletRepository.updateSettings(settings)
        }
    }

    fun updateExerciseRate(exercise: Exercise, newRateSeconds: Int) {
        viewModelScope.launch {
            exerciseRepository.saveExercise(
                exercise.copy(creditSecondsPerUnit = newRateSeconds.coerceAtLeast(0))
            )
        }
    }
}
