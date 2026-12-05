package com.arise.app.domain.blocker

/**
 * Pluggable foreground app detector contract.
 * Phase 0 provides a UsageStatsManager polling implementation; an AccessibilityService
 * implementation can be swapped in behind this interface later without changing policy.
 */
interface ForegroundAppDetector {
    fun detectForegroundApp(isReconcile: Boolean): ForegroundDetectionResult
    fun reset()
}

data class ForegroundDetectionResult(
    val packageName: String?,
    val didForegroundChange: Boolean,
    val detectedAtElapsedMs: Long
)

data class AppUsageEvent(
    val packageName: String,
    val eventType: EventType,
    val timestampMs: Long,
    val className: String? = null
) {
    enum class EventType {
        FOREGROUND,
        BACKGROUND,
        OTHER
    }
}

/**
 * Pure Kotlin state machine for UsageStats event windowing and deduplication.
 * Ensures only the required time window is queried and already-handled events are skipped.
 */
class UsageStatsEventProcessor(
    private val reconcileLookbackMs: Long = DEFAULT_RECONCILE_LOOKBACK_MS
) {
    private var lastEventTimestampMs: Long = 0L
    private var lastTimestampEventKeys: MutableSet<String> = mutableSetOf()
    private var currentForegroundPackage: String? = null

    fun computeQueryWindow(
        nowWallMs: Long,
        isReconcile: Boolean,
        pollIntervalMs: Long
    ): Pair<Long, Long> {
        val safeNow = nowWallMs.coerceAtLeast(1L)
        if (lastEventTimestampMs <= 0L) {
            val lookback = if (isReconcile) reconcileLookbackMs else (pollIntervalMs + INITIAL_OVERLAP_MS)
            return (safeNow - lookback).coerceAtLeast(0L) to safeNow
        }
        if (isReconcile && (safeNow - lastEventTimestampMs) > reconcileLookbackMs) {
            return (safeNow - reconcileLookbackMs).coerceAtLeast(0L) to safeNow
        }
        return lastEventTimestampMs to safeNow
    }

    fun processEvents(events: List<AppUsageEvent>): ProcessOutcome {
        val previousPackage = currentForegroundPackage
        if (events.isEmpty()) {
            return ProcessOutcome(
                foregroundPackage = currentForegroundPackage,
                didChange = false
            )
        }

        val sorted = events.sortedBy { it.timestampMs }
        for (event in sorted) {
            if (event.timestampMs < lastEventTimestampMs) continue
            val key = eventKey(event)
            if (event.timestampMs == lastEventTimestampMs && key in lastTimestampEventKeys) {
                continue
            }

            if (event.timestampMs > lastEventTimestampMs) {
                lastEventTimestampMs = event.timestampMs
                lastTimestampEventKeys = mutableSetOf(key)
            } else {
                lastTimestampEventKeys.add(key)
            }

            when (event.eventType) {
                AppUsageEvent.EventType.FOREGROUND -> {
                    currentForegroundPackage = event.packageName
                }
                AppUsageEvent.EventType.BACKGROUND -> {
                    if (currentForegroundPackage == event.packageName) {
                        currentForegroundPackage = null
                    }
                }
                AppUsageEvent.EventType.OTHER -> Unit
            }
        }

        return ProcessOutcome(
            foregroundPackage = currentForegroundPackage,
            didChange = currentForegroundPackage != previousPackage
        )
    }

    fun applyReconcileFallbackIfUnknown(fallbackPackage: String?): Boolean {
        if (currentForegroundPackage != null || fallbackPackage.isNullOrBlank()) {
            return false
        }
        currentForegroundPackage = fallbackPackage
        return true
    }

    fun currentForeground(): String? = currentForegroundPackage

    fun reset() {
        lastEventTimestampMs = 0L
        lastTimestampEventKeys.clear()
        currentForegroundPackage = null
    }

    private fun eventKey(event: AppUsageEvent): String =
        "${event.timestampMs}|${event.packageName}|${event.className.orEmpty()}|${event.eventType.name}"

    data class ProcessOutcome(
        val foregroundPackage: String?,
        val didChange: Boolean
    )

    companion object {
        const val DEFAULT_RECONCILE_LOOKBACK_MS = 120_000L
        private const val INITIAL_OVERLAP_MS = 5_000L
    }
}
