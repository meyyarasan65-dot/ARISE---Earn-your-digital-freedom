package com.arise.app.service.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.arise.app.data.wallet.WalletRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class ExpiryWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val walletRepository: WalletRepository,
    private val expiryScheduler: ExpiryScheduler
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            walletRepository.reconcileExpiryIfNeeded()
            expiryScheduler.scheduleNextMidnight()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
