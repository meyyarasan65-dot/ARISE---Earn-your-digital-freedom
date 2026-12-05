package com.arise.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.arise.app.data.db.entity.CreditLedgerEntity
import com.arise.app.data.db.entity.WalletSettingsEntity
import com.arise.app.domain.model.LedgerTransactionType
import kotlinx.coroutines.flow.Flow

/**
 * Append-only ledger DAO. Updates and individual row deletes are intentionally omitted
 * so ledger history remains immutable and balance always equals SUM(amountSeconds).
 */
@Dao
interface CreditLedgerDao {
    @Query("SELECT COALESCE(SUM(amountSeconds), 0) FROM credit_ledger")
    fun observeBalanceSeconds(): Flow<Int>

    @Query("SELECT COALESCE(SUM(amountSeconds), 0) FROM credit_ledger")
    suspend fun getBalanceSeconds(): Int

    @Query("SELECT * FROM credit_ledger ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<CreditLedgerEntity>>

    @Query(
        "SELECT COALESCE(SUM(amountSeconds), 0) FROM credit_ledger " +
            "WHERE localDate = :localDate AND amountSeconds > 0"
    )
    fun observeEarnedOnDate(localDate: String): Flow<Int>

    @Query(
        "SELECT COALESCE(SUM(-amountSeconds), 0) FROM credit_ledger " +
            "WHERE localDate = :localDate AND type IN ('SPEND_APP', 'OVERRIDE_DEBT')"
    )
    fun observeSpentOnDate(localDate: String): Flow<Int>

    @Query(
        "SELECT COALESCE(SUM(amountSeconds), 0) FROM credit_ledger " +
            "WHERE localDate = :localDate AND type = :type"
    )
    suspend fun sumByTypeOnDate(localDate: String, type: LedgerTransactionType): Int

    @Query("SELECT EXISTS(SELECT 1 FROM credit_ledger WHERE referenceId = :referenceId)")
    suspend fun existsByReferenceId(referenceId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAppendOnly(entry: CreditLedgerEntity): Long
}

@Dao
interface WalletSettingsDao {
    @Query("SELECT * FROM wallet_settings WHERE id = 1")
    fun observe(): Flow<WalletSettingsEntity?>

    @Query("SELECT * FROM wallet_settings WHERE id = 1")
    suspend fun get(): WalletSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WalletSettingsEntity)
}
