package com.arise.app.domain.blocker

import com.arise.app.domain.model.AppUsageDaily
import com.arise.app.domain.model.AppUsageSummary
import com.arise.app.domain.model.WalletSettings
import java.time.LocalDate

data class PendingUsageDelta(
    val packageName: String,
    val appLabel: String,
    val foregroundSeconds: Int,
    val launchCount: Int,
    val lastUsedEpochMs: Long
)

data class PendingSpendDelta(
    val packageName: String,
    val appLabel: String,
    val secondsToSpend: Int
)

data class PendingFlushBatch(
    val usageDeltas: List<PendingUsageDelta>,
    val spendDeltas: List<PendingSpendDelta>
) {
    val isEmpty: Boolean
        get() = usageDeltas.isEmpty() && spendDeltas.isEmpty()
}

/**
 * In-memory usage and spend accumulator. Keeps per-poll measurements in RAM and triggers
 * batch Room writes only on app switch, screen off, exhaustion, or periodic flush intervals.
 */
class UsageSessionBuffer(
    private val periodicFlushIntervalMs: Long = DEFAULT_PERIODIC_FLUSH_MS
) {
    private var activePackage: String? = null
    private var activeLabel: String = ""
    private var activeBillable: Boolean = false
    private var lastTickElapsedMs: Long = 0L
    private var remainderMs: Long = 0L
    private var lastFlushElapsedMs: Long = 0L

    private val pendingUsage = linkedMapOf<String, PendingUsageDelta>()
    private val pendingSpend = linkedMapOf<String, PendingSpendDelta>()

    fun unbilledSpendTotalSeconds(): Int =
        pendingSpend.values.sumOf { it.secondsToSpend }

    fun unbilledSpendForAppSeconds(packageName: String): Int =
        pendingSpend[packageName]?.secondsToSpend ?: 0

    fun unbilledUsageForAppSeconds(packageName: String): Int =
        pendingUsage[packageName]?.foregroundSeconds ?: 0

    fun onForegroundPoll(
        packageName: String?,
        appLabel: String,
        isBillableRestricted: Boolean,
        nowElapsedMs: Long,
        nowWallMs: Long
    ): Boolean {
        if (lastFlushElapsedMs == 0L) {
            lastFlushElapsedMs = nowElapsedMs
        }

        var shouldFlush = false

        if (packageName != activePackage) {
            accumulateCurrentDelta(nowElapsedMs, nowWallMs)
            if (activePackage != null && hasPendingData()) {
                shouldFlush = true
            }
            activePackage = packageName
            activeLabel = appLabel
            activeBillable = isBillableRestricted
            lastTickElapsedMs = nowElapsedMs
            remainderMs = 0L

            if (!packageName.isNullOrBlank()) {
                addUsage(
                    packageName = packageName,
                    appLabel = appLabel,
                    addedSeconds = 0,
                    addedLaunches = 1,
                    wallMs = nowWallMs
                )
            }
        } else if (!packageName.isNullOrBlank()) {
            activeLabel = appLabel
            activeBillable = isBillableRestricted
            accumulateCurrentDelta(nowElapsedMs, nowWallMs)
            if (nowElapsedMs - lastFlushElapsedMs >= periodicFlushIntervalMs && hasPendingData()) {
                shouldFlush = true
            }
        }

        return shouldFlush
    }

    fun onPauseOrScreenOff(nowElapsedMs: Long, nowWallMs: Long): PendingFlushBatch {
        accumulateCurrentDelta(nowElapsedMs, nowWallMs)
        activePackage = null
        activeLabel = ""
        activeBillable = false
        lastTickElapsedMs = 0L
        remainderMs = 0L
        return drainPending(nowElapsedMs)
    }

    fun drainPending(nowElapsedMs: Long): PendingFlushBatch {
        val batch = PendingFlushBatch(
            usageDeltas = pendingUsage.values.toList(),
            spendDeltas = pendingSpend.values.filter { it.secondsToSpend > 0 }.toList()
        )
        pendingUsage.clear()
        pendingSpend.clear()
        lastFlushElapsedMs = nowElapsedMs
        return batch
    }

    private fun accumulateCurrentDelta(nowElapsedMs: Long, nowWallMs: Long) {
        val pkg = activePackage ?: return
        if (lastTickElapsedMs <= 0L) {
            lastTickElapsedMs = nowElapsedMs
            return
        }
        val rawDeltaMs = (nowElapsedMs - lastTickElapsedMs)
            .coerceIn(0L, MAX_SINGLE_TICK_DELTA_MS)
        lastTickElapsedMs = nowElapsedMs

        val totalMs = remainderMs + rawDeltaMs
        val wholeSeconds = (totalMs / 1000L).toInt()
        remainderMs = totalMs % 1000L

        if (wholeSeconds > 0) {
            addUsage(
                packageName = pkg,
                appLabel = activeLabel,
                addedSeconds = wholeSeconds,
                addedLaunches = 0,
                wallMs = nowWallMs
            )
            if (activeBillable) {
                val prev = pendingSpend[pkg]
                pendingSpend[pkg] = PendingSpendDelta(
                    packageName = pkg,
                    appLabel = activeLabel,
                    secondsToSpend = (prev?.secondsToSpend ?: 0) + wholeSeconds
                )
            }
        }
    }

    private fun addUsage(
        packageName: String,
        appLabel: String,
        addedSeconds: Int,
        addedLaunches: Int,
        wallMs: Long
    ) {
        val prev = pendingUsage[packageName]
        pendingUsage[packageName] = if (prev == null) {
            PendingUsageDelta(
                packageName = packageName,
                appLabel = appLabel,
                foregroundSeconds = addedSeconds,
                launchCount = addedLaunches,
                lastUsedEpochMs = wallMs
            )
        } else {
            prev.copy(
                appLabel = appLabel.ifBlank { prev.appLabel },
                foregroundSeconds = prev.foregroundSeconds + addedSeconds,
                launchCount = prev.launchCount + addedLaunches,
                lastUsedEpochMs = maxOf(prev.lastUsedEpochMs, wallMs)
            )
        }
    }

    private fun hasPendingData(): Boolean =
        pendingUsage.isNotEmpty() || pendingSpend.values.any { it.secondsToSpend > 0 }

    companion object {
        const val DEFAULT_PERIODIC_FLUSH_MS = 120_000L
        private const val MAX_SINGLE_TICK_DELTA_MS = 30_000L
    }
}

data class UsageOverviewStats(
    val todayTotalSeconds: Int,
    val weeklyTotalSeconds: Int,
    val averageDailyScreenTimeSeconds: Int,
    val mostUsedApps: List<AppUsageSummary>
)

object UsageStatsAnalytics {

    fun summarize(
        rows: List<AppUsageDaily>,
        restrictedPackages: Set<String>,
        today: LocalDate,
        weeklyMode: Boolean
    ): UsageOverviewStats {
        val todayStr = today.toString()
        val weekStartStr = today.minusDays(6).toString()

        val todayRows = rows.filter { it.localDate == todayStr }
        val weekRows = rows.filter { it.localDate >= weekStartStr && it.localDate <= todayStr }

        val todayTotal = todayRows.sumOf { it.foregroundSeconds }
        val weekTotal = weekRows.sumOf { it.foregroundSeconds }
        val activeDaysInWeek = weekRows
            .filter { it.foregroundSeconds > 0 || it.launchCount > 0 }
            .map { it.localDate }
            .distinct()
            .size
            .coerceAtLeast(1)

        val scopedRows = if (weeklyMode) weekRows else todayRows
        val byPackage = linkedMapOf<String, AppUsageSummary>()
        for (row in scopedRows) {
            val prev = byPackage[row.packageName]
            byPackage[row.packageName] = if (prev == null) {
                AppUsageSummary(
                    packageName = row.packageName,
                    appLabel = row.appLabel,
                    totalForegroundSeconds = row.foregroundSeconds,
                    totalLaunches = row.launchCount,
                    isRestricted = row.packageName in restrictedPackages
                )
            } else {
                prev.copy(
                    appLabel = row.appLabel.ifBlank { prev.appLabel },
                    totalForegroundSeconds = prev.totalForegroundSeconds + row.foregroundSeconds,
                    totalLaunches = prev.totalLaunches + row.launchCount
                )
            }
        }

        val sortedApps = byPackage.values
            .sortedWith(
                compareByDescending<AppUsageSummary> { it.totalForegroundSeconds }
                    .thenByDescending { it.totalLaunches }
            )

        return UsageOverviewStats(
            todayTotalSeconds = todayTotal,
            weeklyTotalSeconds = weekTotal,
            averageDailyScreenTimeSeconds = weekTotal / activeDaysInWeek,
            mostUsedApps = sortedApps
        )
    }
}

data class AllowanceAlertDecision(
    val sendNinetyPercentAlert: Boolean,
    val sendExhaustedAlert: Boolean
)

object AllowanceAlertEvaluator {

    fun evaluate(
        spentTodaySeconds: Int,
        balanceSeconds: Int,
        settings: WalletSettings,
        todayStr: String,
        justBlockedRestrictedApp: Boolean
    ): AllowanceAlertDecision {
        val cap = settings.dailyEntertainmentCapSeconds.coerceAtLeast(1)
        val ninetyThreshold = (cap * 9L / 10L).toInt()
        val shouldNinety = spentTodaySeconds >= ninetyThreshold &&
            spentTodaySeconds < cap &&
            settings.lastNinetyPercentAlertDate != todayStr

        val isExhausted = balanceSeconds <= 0 || spentTodaySeconds >= cap
        val shouldExhausted = justBlockedRestrictedApp &&
            isExhausted &&
            settings.lastExhaustedAlertDate != todayStr

        return AllowanceAlertDecision(
            sendNinetyPercentAlert = shouldNinety,
            sendExhaustedAlert = shouldExhausted
        )
    }
}
