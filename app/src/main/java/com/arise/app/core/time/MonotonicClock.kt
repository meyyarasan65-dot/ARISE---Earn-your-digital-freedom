package com.arise.app.core.time

import android.os.SystemClock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Abstraction over Android clocks so duration and interval logic always uses
 * monotonic elapsed time (`SystemClock.elapsedRealtime`), while UsageStats queries
 * can request wall-clock epoch millis where Android's API requires it.
 */
interface MonotonicClock {
    fun elapsedRealtimeMs(): Long
    fun wallTimeMs(): Long
}

@Singleton
class SystemMonotonicClock @Inject constructor() : MonotonicClock {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
    override fun wallTimeMs(): Long = System.currentTimeMillis()
}
