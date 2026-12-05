package com.arise.app.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.arise.app.domain.model.ExpirationMode
import com.arise.app.domain.model.LedgerTransactionType

@Entity(
    tableName = "credit_ledger",
    indices = [
        Index(value = ["referenceId"], unique = true),
        Index(value = ["localDate"]),
        Index(value = ["createdAtEpochMs"])
    ]
)
data class CreditLedgerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val referenceId: String,
    val type: LedgerTransactionType,
    val amountSeconds: Int,
    val balanceAfterSeconds: Int,
    val activityLabel: String,
    val appPackageName: String?,
    val appLabel: String?,
    val localDate: String,
    val createdAtEpochMs: Long,
    val note: String
)

@Entity(tableName = "wallet_settings")
data class WalletSettingsEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    val dailyWorkoutCapSeconds: Int,
    val dailyFocusCapSeconds: Int,
    val dailyEntertainmentCapSeconds: Int,
    val perAppDailyCapSeconds: Int,
    val expirationMode: ExpirationMode,
    val maxCarryOverSeconds: Int,
    val dailyOverrideLimit: Int = 2,
    val focusReward25MinSeconds: Int = 300,
    val focusReward45MinSeconds: Int = 600,
    val focusReward50MinSeconds: Int = 720,
    val focusReward90MinSeconds: Int = 1500,
    val focusCustomRewardPerMinuteSeconds: Int = 12,
    val lastReconciledDate: String?,
    val lastNinetyPercentAlertDate: String? = null,
    val lastExhaustedAlertDate: String? = null
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
