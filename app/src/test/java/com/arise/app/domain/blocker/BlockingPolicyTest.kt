package com.arise.app.domain.blocker

import com.arise.app.domain.model.RestrictedApp
import com.arise.app.domain.model.WalletSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockingPolicyTest {

    private val policy = BlockingPolicy()
    private val settings = WalletSettings(
        dailyEntertainmentCapSeconds = 9_000,
        perAppDailyCapSeconds = 1_800
    )

    private fun eval(
        pkg: String? = "com.instagram.android",
        enabled: Boolean = true,
        restricted: RestrictedApp? = RestrictedApp("com.instagram.android", "Instagram"),
        whitelisted: Boolean = false,
        balance: Int = 600,
        spentToday: Int = 0,
        appSpentToday: Int = 0,
        overrideExpiresAt: Long? = null,
        nowElapsedMs: Long = 10_000L
    ): BlockDecision = policy.evaluate(
        EnforcementEvaluationInput(
            isEnforcementEnabled = enabled,
            foregroundPackage = pkg,
            restrictedApp = restricted,
            isEssentialOrStudyWhitelisted = whitelisted,
            effectiveBalanceSeconds = balance,
            effectiveSpentTodaySeconds = spentToday,
            effectiveAppSpentTodaySeconds = appSpentToday,
            settings = settings,
            activeOverrideExpiresAtElapsedMs = overrideExpiresAt,
            nowElapsedMs = nowElapsedMs
        )
    )

    @Test
    fun `essential or study whitelisted apps never block even if marked restricted`() {
        val decision = eval(whitelisted = true, balance = 0)
        assertFalse(decision.shouldBlock)
        assertFalse(decision.shouldDrainCredits)
    }

    @Test
    fun `allows restricted app with positive balance and drains credits`() {
        val decision = eval(balance = 300, spentToday = 100, appSpentToday = 100)
        assertFalse(decision.shouldBlock)
        assertTrue(decision.shouldDrainCredits)
    }

    @Test
    fun `blocks at zero balance or per-app cap or daily entertainment cap`() {
        val zeroBalance = eval(balance = 0)
        assertTrue(zeroBalance.shouldBlock)
        assertEquals(BlockReason.ZERO_BALANCE, zeroBalance.reason)

        val perAppCap = eval(balance = 1000, appSpentToday = 1800)
        assertTrue(perAppCap.shouldBlock)
        assertEquals(BlockReason.PER_APP_CAP_REACHED, perAppCap.reason)

        val dailyCap = eval(balance = 1000, spentToday = 9000)
        assertTrue(dailyCap.shouldBlock)
        assertEquals(BlockReason.DAILY_ENTERTAINMENT_CAP_REACHED, dailyCap.reason)
    }

    @Test
    fun `active manual override unblocks without draining credits again`() {
        val duringOverride = eval(balance = -300, overrideExpiresAt = 50_000L, nowElapsedMs = 20_000L)
        assertFalse(duringOverride.shouldBlock)
        assertFalse(duringOverride.shouldDrainCredits)

        val afterOverride = eval(balance = -300, overrideExpiresAt = 50_000L, nowElapsedMs = 50_000L)
        assertTrue(afterOverride.shouldBlock)
        assertEquals(BlockReason.ZERO_BALANCE, afterOverride.reason)
    }

    @Test
    fun `does not block when enforcement is disabled`() {
        val disabled = eval(enabled = false, balance = 0)
        assertFalse(disabled.shouldBlock)
        assertFalse(disabled.shouldDrainCredits)
    }

    @Test
    fun `study mode blocks selected app even with positive balance and without credit drain`() {
        val studyBlocked = policy.evaluate(
            EnforcementEvaluationInput(
                isEnforcementEnabled = false,
                foregroundPackage = "com.instagram.android",
                restrictedApp = null,
                isEssentialOrStudyWhitelisted = false,
                isBlockedByStudyMode = true,
                effectiveBalanceSeconds = 1200,
                effectiveSpentTodaySeconds = 0,
                effectiveAppSpentTodaySeconds = 0,
                settings = settings,
                activeOverrideExpiresAtElapsedMs = 99_000L,
                nowElapsedMs = 10_000L
            )
        )
        assertTrue(studyBlocked.shouldBlock)
        assertFalse(studyBlocked.shouldDrainCredits)
        assertEquals(BlockReason.STUDY_MODE_ACTIVE, studyBlocked.reason)
    }
}
