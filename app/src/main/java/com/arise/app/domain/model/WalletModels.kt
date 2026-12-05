package com.arise.app.domain.model

enum class LedgerTransactionType(val displayName: String) {
    EARN_WORKOUT("Workout"),
    EARN_FOCUS("Focus"),
    SPEND_APP("App usage"),
    EXPIRY("Expiry"),
    OVERRIDE_DEBT("Manual override")
}

enum class ExpirationMode(val displayName: String) {
    CAPPED_CARRY_OVER("Carry over up to max"),
    MIDNIGHT_RESET("Reset to zero at midnight")
}

data class CreditLedgerEntry(
    val id: Long = 0L,
    val referenceId: String,
    val type: LedgerTransactionType,
    val amountSeconds: Int,
    val balanceAfterSeconds: Int,
    val activityLabel: String,
    val appPackageName: String? = null,
    val appLabel: String? = null,
    val localDate: String,
    val createdAtEpochMs: Long,
    val note: String = ""
)

data class WalletSettings(
    val dailyWorkoutCapSeconds: Int = DEFAULT_WORKOUT_CAP_SECONDS,
    val dailyFocusCapSeconds: Int = DEFAULT_FOCUS_CAP_SECONDS,
    val dailyEntertainmentCapSeconds: Int = DEFAULT_ENTERTAINMENT_CAP_SECONDS,
    val perAppDailyCapSeconds: Int = 0,
    val expirationMode: ExpirationMode = ExpirationMode.CAPPED_CARRY_OVER,
    val maxCarryOverSeconds: Int = DEFAULT_MAX_CARRY_OVER_SECONDS,
    val dailyOverrideLimit: Int = DEFAULT_DAILY_OVERRIDE_LIMIT,
    val focusReward25MinSeconds: Int = DEFAULT_FOCUS_25_REWARD_SECONDS,
    val focusReward45MinSeconds: Int = DEFAULT_FOCUS_45_REWARD_SECONDS,
    val focusReward50MinSeconds: Int = DEFAULT_FOCUS_50_REWARD_SECONDS,
    val focusReward90MinSeconds: Int = DEFAULT_FOCUS_90_REWARD_SECONDS,
    val focusCustomRewardPerMinuteSeconds: Int = DEFAULT_FOCUS_CUSTOM_PER_MIN_SECONDS,
    val lastReconciledDate: String? = null,
    val lastNinetyPercentAlertDate: String? = null,
    val lastExhaustedAlertDate: String? = null
) {
    companion object {
        const val DEFAULT_WORKOUT_CAP_SECONDS = 90 * 60
        const val DEFAULT_FOCUS_CAP_SECONDS = 60 * 60
        const val DEFAULT_ENTERTAINMENT_CAP_SECONDS = 150 * 60
        const val DEFAULT_MAX_CARRY_OVER_SECONDS = 120 * 60
        const val DEFAULT_DAILY_OVERRIDE_LIMIT = 2
        const val DEFAULT_FOCUS_25_REWARD_SECONDS = 5 * 60
        const val DEFAULT_FOCUS_45_REWARD_SECONDS = 10 * 60
        const val DEFAULT_FOCUS_50_REWARD_SECONDS = 12 * 60
        const val DEFAULT_FOCUS_90_REWARD_SECONDS = 25 * 60
        const val DEFAULT_FOCUS_CUSTOM_PER_MIN_SECONDS = 12
    }
}
