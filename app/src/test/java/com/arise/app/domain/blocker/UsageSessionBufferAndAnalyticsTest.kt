package com.arise.app.domain.blocker

import com.arise.app.domain.model.AppUsageDaily
import com.arise.app.domain.model.WalletSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UsageSessionBufferAndAnalyticsTest {

    @Test
    fun `usage buffer accumulates in memory and flushes on app switch and pause`() {
        val buffer = UsageSessionBuffer(periodicFlushIntervalMs = 60_000L)

        // First poll opens Instagram -> launchCount = 1, 0s elapsed yet, no flush yet
        assertFalse(buffer.onForegroundPoll("com.instagram.android", "Instagram", true, 1_000L, 10_000L))
        // 3s later -> still Instagram, 3s accumulated, under periodic interval
        assertFalse(buffer.onForegroundPoll("com.instagram.android", "Instagram", true, 4_000L, 13_000L))
        assertEquals(3, buffer.unbilledSpendTotalSeconds())
        assertEquals(3, buffer.unbilledSpendForAppSeconds("com.instagram.android"))

        // 3s later -> switches to YouTube -> triggers flush
        assertTrue(buffer.onForegroundPoll("com.google.android.youtube", "YouTube", true, 7_000L, 16_000L))
        val batch1 = buffer.drainPending(7_000L)
        val ig = batch1.usageDeltas.first { it.packageName == "com.instagram.android" }
        assertEquals(6, ig.foregroundSeconds)
        assertEquals(1, ig.launchCount)
        assertEquals(6, batch1.spendDeltas.single().secondsToSpend)

        // Screen off after 5s in YouTube
        val batch2 = buffer.onPauseOrScreenOff(12_000L, 21_000L)
        val yt = batch2.usageDeltas.single()
        val totalYtLaunches =
            batch1.usageDeltas.filter { it.packageName == "com.google.android.youtube" }.sumOf { it.launchCount } +
                batch2.usageDeltas.filter { it.packageName == "com.google.android.youtube" }.sumOf { it.launchCount }
        assertEquals("com.google.android.youtube", yt.packageName)
        assertEquals(5, yt.foregroundSeconds)
        assertEquals(1, totalYtLaunches)
        assertEquals(5, batch2.spendDeltas.single().secondsToSpend)
    }

    @Test
    fun `usage analytics computes daily, weekly, average, and most-used ordering`() {
        val today = LocalDate.of(2026, 12, 5)
        val rows = listOf(
            AppUsageDaily("com.youtube", "YouTube", today.toString(), 600, 4, 1_000L),
            AppUsageDaily("com.ig", "Instagram", today.toString(), 300, 3, 2_000L),
            AppUsageDaily("com.youtube", "YouTube", today.minusDays(2).toString(), 900, 5, 3_000L)
        )

        val dailyStats = UsageStatsAnalytics.summarize(
            rows = rows,
            restrictedPackages = setOf("com.youtube"),
            today = today,
            weeklyMode = false
        )
        assertEquals(900, dailyStats.todayTotalSeconds)
        assertEquals(1800, dailyStats.weeklyTotalSeconds)
        assertEquals(900, dailyStats.averageDailyScreenTimeSeconds) // 2 active days in week
        assertEquals("com.youtube", dailyStats.mostUsedApps.first().packageName)
        assertTrue(dailyStats.mostUsedApps.first().isRestricted)

        val weeklyStats = UsageStatsAnalytics.summarize(
            rows = rows,
            restrictedPackages = setOf("com.youtube"),
            today = today,
            weeklyMode = true
        )
        assertEquals(1500, weeklyStats.mostUsedApps.first().totalForegroundSeconds)
        assertEquals(9, weeklyStats.mostUsedApps.first().totalLaunches)
    }

    @Test
    fun `allowance alert evaluator fires once per day at 90 percent and exhaustion`() {
        val settings = WalletSettings(dailyEntertainmentCapSeconds = 1_000)

        val ninety = AllowanceAlertEvaluator.evaluate(
            spentTodaySeconds = 900,
            balanceSeconds = 100,
            settings = settings,
            todayStr = "2026-12-05",
            justBlockedRestrictedApp = false
        )
        assertTrue(ninety.sendNinetyPercentAlert)
        assertFalse(ninety.sendExhaustedAlert)

        val alreadySentNinety = AllowanceAlertEvaluator.evaluate(
            spentTodaySeconds = 950,
            balanceSeconds = 50,
            settings = settings.copy(lastNinetyPercentAlertDate = "2026-12-05"),
            todayStr = "2026-12-05",
            justBlockedRestrictedApp = false
        )
        assertFalse(alreadySentNinety.sendNinetyPercentAlert)

        val exhausted = AllowanceAlertEvaluator.evaluate(
            spentTodaySeconds = 950,
            balanceSeconds = 0,
            settings = settings.copy(lastNinetyPercentAlertDate = "2026-12-05"),
            todayStr = "2026-12-05",
            justBlockedRestrictedApp = true
        )
        assertTrue(exhausted.sendExhaustedAlert)
    }
}
