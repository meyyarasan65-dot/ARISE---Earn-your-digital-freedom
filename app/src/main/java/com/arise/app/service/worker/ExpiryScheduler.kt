package com.arise.app.service.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.arise.app.core.time.MonotonicClock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExpiryScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: MonotonicClock
) {
    fun schedule() {
        scheduleNextMidnight()
        scheduleDailyPeriodicFallback()
    }

    fun cancelScheduled() {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(UNIQUE_MIDNIGHT_WORK)
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
    }

    fun scheduleNextMidnight() {
        val zone = ZoneId.systemDefault()
        val nowZoned = Instant.ofEpochMilli(clock.wallTimeMs()).atZone(zone)
        val nextMidnight = nowZoned.toLocalDate().plusDays(1).atStartOfDay(zone).plusSeconds(5)
        val delayMs = Duration.between(nowZoned, nextMidnight).toMillis().coerceAtLeast(60_000L)

        val request = OneTimeWorkRequestBuilder<ExpiryWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_MIDNIGHT_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun scheduleDailyPeriodicFallback() {
        val request = PeriodicWorkRequestBuilder<ExpiryWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private companion object {
        const val UNIQUE_MIDNIGHT_WORK = "arise_midnight_expiry_one_shot"
        const val UNIQUE_PERIODIC_WORK = "arise_daily_expiry_periodic"
    }
}
