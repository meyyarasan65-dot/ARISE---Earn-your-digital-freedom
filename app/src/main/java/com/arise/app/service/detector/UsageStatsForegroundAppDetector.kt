package com.arise.app.service.detector

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.domain.blocker.AppUsageEvent
import com.arise.app.domain.blocker.ForegroundAppDetector
import com.arise.app.domain.blocker.ForegroundDetectionResult
import com.arise.app.domain.blocker.UsageStatsEventProcessor
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UsageStatsForegroundAppDetector @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val clock: MonotonicClock,
    private val preferencesRepository: BlockerPreferencesRepository
) : ForegroundAppDetector {

    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private val processor = UsageStatsEventProcessor()

    override fun detectForegroundApp(isReconcile: Boolean): ForegroundDetectionResult {
        val manager = usageStatsManager
        val elapsedNow = clock.elapsedRealtimeMs()
        if (manager == null) {
            return ForegroundDetectionResult(
                packageName = null,
                didForegroundChange = false,
                detectedAtElapsedMs = elapsedNow
            )
        }

        val nowWall = clock.wallTimeMs()
        val pollIntervalMs = preferencesRepository.config.value.pollingIntervalSeconds * 1000L
        val (beginTime, endTime) = processor.computeQueryWindow(
            nowWallMs = nowWall,
            isReconcile = isReconcile,
            pollIntervalMs = pollIntervalMs
        )

        val collectedEvents = mutableListOf<AppUsageEvent>()
        val usageEvents = manager.queryEvents(beginTime, endTime)
        val eventOut = UsageEvents.Event()

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(eventOut)
            val mappedType = mapEventType(eventOut.eventType)
            if (mappedType != AppUsageEvent.EventType.OTHER && !eventOut.packageName.isNullOrBlank()) {
                collectedEvents.add(
                    AppUsageEvent(
                        packageName = eventOut.packageName,
                        eventType = mappedType,
                        timestampMs = eventOut.timeStamp,
                        className = eventOut.className
                    )
                )
            }
        }

        val outcome = processor.processEvents(collectedEvents)
        var didChange = outcome.didChange
        var resolvedPackage = outcome.foregroundPackage

        if (isReconcile && resolvedPackage == null) {
            val fallbackPackage = queryMostRecentPackage(manager, nowWall)
            if (processor.applyReconcileFallbackIfUnknown(fallbackPackage)) {
                resolvedPackage = processor.currentForeground()
                didChange = true
            }
        }

        return ForegroundDetectionResult(
            packageName = resolvedPackage,
            didForegroundChange = didChange,
            detectedAtElapsedMs = elapsedNow
        )
    }

    override fun reset() {
        processor.reset()
    }

    private fun mapEventType(rawType: Int): AppUsageEvent.EventType {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return when (rawType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> AppUsageEvent.EventType.FOREGROUND
                UsageEvents.Event.ACTIVITY_PAUSED -> AppUsageEvent.EventType.BACKGROUND
                else -> AppUsageEvent.EventType.OTHER
            }
        }
        @Suppress("DEPRECATION")
        return when (rawType) {
            UsageEvents.Event.MOVE_TO_FOREGROUND -> AppUsageEvent.EventType.FOREGROUND
            UsageEvents.Event.MOVE_TO_BACKGROUND -> AppUsageEvent.EventType.BACKGROUND
            else -> AppUsageEvent.EventType.OTHER
        }
    }

    private fun queryMostRecentPackage(
        manager: UsageStatsManager,
        nowWallMs: Long
    ): String? {
        val start = (nowWallMs - RECONCILE_STATS_FALLBACK_WINDOW_MS).coerceAtLeast(0L)
        val stats = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, nowWallMs)
            ?: return null
        return stats
            .asSequence()
            .filter { !it.packageName.isNullOrBlank() && it.lastTimeUsed >= start }
            .maxByOrNull { it.lastTimeUsed }
            ?.packageName
    }

    private companion object {
        const val RECONCILE_STATS_FALLBACK_WINDOW_MS = 10 * 60_000L
    }
}
