package com.arise.app.domain.blocker

import com.arise.app.domain.model.RestrictedApp
import com.arise.app.domain.model.WalletSettings
import javax.inject.Inject
import javax.inject.Singleton

enum class BlockReason {
    NONE,
    ZERO_BALANCE,
    PER_APP_CAP_REACHED,
    DAILY_ENTERTAINMENT_CAP_REACHED,
    STUDY_MODE_ACTIVE
}

data class EnforcementEvaluationInput(
    val isEnforcementEnabled: Boolean,
    val foregroundPackage: String?,
    val restrictedApp: RestrictedApp?,
    val isEssentialOrStudyWhitelisted: Boolean,
    val isBlockedByStudyMode: Boolean = false,
    val effectiveBalanceSeconds: Int,
    val effectiveSpentTodaySeconds: Int,
    val effectiveAppSpentTodaySeconds: Int,
    val settings: WalletSettings,
    val activeOverrideExpiresAtElapsedMs: Long?,
    val nowElapsedMs: Long
)

data class BlockDecision(
    val shouldBlock: Boolean,
    val shouldDrainCredits: Boolean,
    val targetPackage: String?,
    val reason: BlockReason = BlockReason.NONE
)

@Singleton
class BlockingPolicy @Inject constructor() {

    fun evaluate(input: EnforcementEvaluationInput): BlockDecision {
        val pkg = input.foregroundPackage
        if (pkg.isNullOrBlank() || input.isEssentialOrStudyWhitelisted) {
            return BlockDecision(shouldBlock = false, shouldDrainCredits = false, targetPackage = null)
        }
        if (input.isBlockedByStudyMode) {
            return BlockDecision(
                shouldBlock = true,
                shouldDrainCredits = false,
                targetPackage = pkg,
                reason = BlockReason.STUDY_MODE_ACTIVE
            )
        }
        if (!input.isEnforcementEnabled || input.restrictedApp == null) {
            return BlockDecision(shouldBlock = false, shouldDrainCredits = false, targetPackage = null)
        }

        val overrideExpires = input.activeOverrideExpiresAtElapsedMs
        if (overrideExpires != null && input.nowElapsedMs < overrideExpires) {
            // Manual override already deducted debt up front; allow app without draining again.
            return BlockDecision(
                shouldBlock = false,
                shouldDrainCredits = false,
                targetPackage = pkg
            )
        }

        val perAppCap = input.restrictedApp.perAppDailyCapSeconds
            ?: input.settings.perAppDailyCapSeconds

        if (input.effectiveSpentTodaySeconds >= input.settings.dailyEntertainmentCapSeconds) {
            return BlockDecision(
                shouldBlock = true,
                shouldDrainCredits = false,
                targetPackage = pkg,
                reason = BlockReason.DAILY_ENTERTAINMENT_CAP_REACHED
            )
        }

        if (perAppCap > 0 && input.effectiveAppSpentTodaySeconds >= perAppCap) {
            return BlockDecision(
                shouldBlock = true,
                shouldDrainCredits = false,
                targetPackage = pkg,
                reason = BlockReason.PER_APP_CAP_REACHED
            )
        }

        if (input.effectiveBalanceSeconds <= 0) {
            return BlockDecision(
                shouldBlock = true,
                shouldDrainCredits = false,
                targetPackage = pkg,
                reason = BlockReason.ZERO_BALANCE
            )
        }

        return BlockDecision(
            shouldBlock = false,
            shouldDrainCredits = true,
            targetPackage = pkg
        )
    }
}
