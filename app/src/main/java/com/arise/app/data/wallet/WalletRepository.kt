package com.arise.app.data.wallet

import androidx.room.withTransaction
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.db.AriseDatabase
import com.arise.app.data.db.dao.CreditLedgerDao
import com.arise.app.data.db.dao.ExerciseDao
import com.arise.app.data.db.dao.WalletSettingsDao
import com.arise.app.data.db.dao.WorkoutDao
import com.arise.app.data.db.entity.CreditLedgerEntity
import com.arise.app.data.db.entity.WalletSettingsEntity
import com.arise.app.data.training.toDomain
import com.arise.app.domain.model.CreditLedgerEntry
import com.arise.app.domain.model.ExpirationMode
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.model.WorkoutSession
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.wallet.ExpiryCalculator
import com.arise.app.domain.wallet.WorkoutRewardCalculator
import com.arise.app.domain.wallet.WorkoutRewardResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletRepository @Inject constructor(
    private val database: AriseDatabase,
    private val creditLedgerDao: CreditLedgerDao,
    private val walletSettingsDao: WalletSettingsDao,
    private val workoutDao: WorkoutDao,
    private val exerciseDao: ExerciseDao,
    private val clock: MonotonicClock
) {
    fun observeBalanceSeconds(): Flow<Int> = creditLedgerDao.observeBalanceSeconds()

    suspend fun getBalanceSeconds(): Int = creditLedgerDao.getBalanceSeconds()

    fun observeLedgerEntries(): Flow<List<CreditLedgerEntry>> =
        creditLedgerDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    fun observeEarnedTodaySeconds(): Flow<Int> =
        creditLedgerDao.observeEarnedOnDate(todayLocalDate().toString())

    fun observeSpentTodaySeconds(): Flow<Int> =
        creditLedgerDao.observeSpentOnDate(todayLocalDate().toString())

    fun observeSettings(): Flow<WalletSettings> =
        walletSettingsDao.observe().map { it?.toDomain() ?: WalletSettings() }

    suspend fun getSettings(): WalletSettings =
        walletSettingsDao.get()?.toDomain() ?: WalletSettings()

    suspend fun updateSettings(settings: WalletSettings) {
        database.withTransaction {
            val current = walletSettingsDao.get()
            walletSettingsDao.upsert(
                WalletSettingsEntity(
                    id = WalletSettingsEntity.SINGLETON_ID,
                    dailyWorkoutCapSeconds = settings.dailyWorkoutCapSeconds.coerceAtLeast(60),
                    dailyFocusCapSeconds = settings.dailyFocusCapSeconds.coerceAtLeast(60),
                    dailyEntertainmentCapSeconds = settings.dailyEntertainmentCapSeconds.coerceAtLeast(60),
                    perAppDailyCapSeconds = settings.perAppDailyCapSeconds.coerceAtLeast(0),
                    expirationMode = settings.expirationMode,
                    maxCarryOverSeconds = settings.maxCarryOverSeconds.coerceAtLeast(0),
                    dailyOverrideLimit = settings.dailyOverrideLimit.coerceIn(0, 10),
                    focusReward25MinSeconds = settings.focusReward25MinSeconds.coerceAtLeast(0),
                    focusReward45MinSeconds = settings.focusReward45MinSeconds.coerceAtLeast(0),
                    focusReward50MinSeconds = settings.focusReward50MinSeconds.coerceAtLeast(0),
                    focusReward90MinSeconds = settings.focusReward90MinSeconds.coerceAtLeast(0),
                    focusCustomRewardPerMinuteSeconds = settings.focusCustomRewardPerMinuteSeconds.coerceAtLeast(0),
                    lastReconciledDate = current?.lastReconciledDate ?: settings.lastReconciledDate,
                    lastNinetyPercentAlertDate = current?.lastNinetyPercentAlertDate
                        ?: settings.lastNinetyPercentAlertDate,
                    lastExhaustedAlertDate = current?.lastExhaustedAlertDate
                        ?: settings.lastExhaustedAlertDate
                )
            )
        }
    }

    /**
     * Awards credits for a completed workout exactly once inside a single Room transaction.
     * Unique referenceId (`workout:<sessionId>`) prevents duplicate rewards at the SQLite level.
     */
    suspend fun awardWorkoutReward(sessionId: Long): WorkoutRewardResult? {
        return database.withTransaction {
            reconcileExpiryInTx()

            val relation = workoutDao.getSessionById(sessionId) ?: return@withTransaction null
            val sessionWithSets = WorkoutSessionWithSets(
                session = WorkoutSession(
                    id = relation.session.id,
                    title = relation.session.title,
                    routineId = relation.session.routineId,
                    status = relation.session.status,
                    startedAtEpochMs = relation.session.startedAtEpochMs,
                    endedAtEpochMs = relation.session.endedAtEpochMs,
                    activeDurationSeconds = relation.session.activeDurationSeconds,
                    lastResumedElapsedMs = relation.session.lastResumedElapsedMs,
                    accumulatedBeforeResumeSeconds = relation.session.accumulatedBeforeResumeSeconds,
                    notes = relation.session.notes
                ),
                sets = relation.sets.sortedWith(compareBy({ it.setOrder }, { it.id })).map { it.toDomain() }
            )

            val refId = workoutReferenceId(sessionId)
            if (creditLedgerDao.existsByReferenceId(refId)) {
                return@withTransaction WorkoutRewardResult(
                    sessionId = sessionId,
                    workoutTitle = sessionWithSets.session.title,
                    lines = emptyList(),
                    rawTotalSeconds = 0,
                    creditedSeconds = 0,
                    capHit = false,
                    capNotice = "Reward already credited for this workout.",
                    newBalanceSeconds = creditLedgerDao.getBalanceSeconds(),
                    alreadyCredited = true
                )
            }

            val today = todayLocalDate()
            val todayStr = today.toString()
            val settings = ensureSettingsInTx()
            val exercisesById = exerciseDao.getAll().associate { it.id to it.toDomain() }
            val alreadyEarnedWorkout = creditLedgerDao.sumByTypeOnDate(
                localDate = todayStr,
                type = LedgerTransactionType.EARN_WORKOUT
            )

            val calculated = WorkoutRewardCalculator.calculate(
                sessionWithSets = sessionWithSets,
                exercisesById = exercisesById,
                alreadyEarnedWorkoutTodaySeconds = alreadyEarnedWorkout,
                settings = settings
            ) ?: return@withTransaction null

            val currentBalance = creditLedgerDao.getBalanceSeconds()
            val newBalance = currentBalance + calculated.creditedSeconds
            val nowMs = clock.wallTimeMs()

            val insertedRowId = creditLedgerDao.insertAppendOnly(
                CreditLedgerEntity(
                    referenceId = refId,
                    type = LedgerTransactionType.EARN_WORKOUT,
                    amountSeconds = calculated.creditedSeconds,
                    balanceAfterSeconds = newBalance,
                    activityLabel = "Workout: ${calculated.workoutTitle}",
                    appPackageName = null,
                    appLabel = null,
                    localDate = todayStr,
                    createdAtEpochMs = nowMs,
                    note = calculated.capNotice.orEmpty()
                )
            )

            if (insertedRowId == -1L) {
                return@withTransaction calculated.copy(
                    creditedSeconds = 0,
                    newBalanceSeconds = creditLedgerDao.getBalanceSeconds(),
                    alreadyCredited = true
                )
            }

            calculated.copy(newBalanceSeconds = newBalance, alreadyCredited = false)
        }
    }

    /**
     * Checks whether the local date advanced since the last expiry reconciliation and writes
     * at most one EXPIRY ledger transaction for today (`expiry:YYYY-MM-DD`).
     */
    suspend fun reconcileExpiryIfNeeded(): Int {
        return database.withTransaction {
            reconcileExpiryInTx()
        }
    }

    private suspend fun reconcileExpiryInTx(): Int {
        val today = todayLocalDate()
        val todayStr = today.toString()
        val settingsEntity = ensureSettingsEntityInTx()
        val settings = settingsEntity.toDomain()
        val currentBalance = creditLedgerDao.getBalanceSeconds()
        val calc = ExpiryCalculator.calculate(currentBalance, settings, today)

        var expiredSeconds = 0
        if (calc.expiryAmountSeconds > 0) {
            val expiryRefId = "expiry:$todayStr"
            if (!creditLedgerDao.existsByReferenceId(expiryRefId)) {
                val newBalance = currentBalance - calc.expiryAmountSeconds
                val rowId = creditLedgerDao.insertAppendOnly(
                    CreditLedgerEntity(
                        referenceId = expiryRefId,
                        type = LedgerTransactionType.EXPIRY,
                        amountSeconds = -calc.expiryAmountSeconds,
                        balanceAfterSeconds = newBalance,
                        activityLabel = calc.activityLabel,
                        appPackageName = null,
                        appLabel = null,
                        localDate = todayStr,
                        createdAtEpochMs = clock.wallTimeMs(),
                        note = calc.note
                    )
                )
                if (rowId != -1L) {
                    expiredSeconds = calc.expiryAmountSeconds
                }
            }
        }

        if (calc.shouldUpdateReconciledDate) {
            walletSettingsDao.upsert(
                settingsEntity.copy(lastReconciledDate = todayStr)
            )
        }
        return expiredSeconds
    }

    private suspend fun ensureSettingsInTx(): WalletSettings =
        ensureSettingsEntityInTx().toDomain()

    private suspend fun ensureSettingsEntityInTx(): WalletSettingsEntity {
        val existing = walletSettingsDao.get()
        if (existing != null) return existing
        val defaults = WalletSettings()
        val entity = WalletSettingsEntity(
            id = WalletSettingsEntity.SINGLETON_ID,
            dailyWorkoutCapSeconds = defaults.dailyWorkoutCapSeconds,
            dailyFocusCapSeconds = defaults.dailyFocusCapSeconds,
            dailyEntertainmentCapSeconds = defaults.dailyEntertainmentCapSeconds,
            perAppDailyCapSeconds = defaults.perAppDailyCapSeconds,
            expirationMode = defaults.expirationMode,
            maxCarryOverSeconds = defaults.maxCarryOverSeconds,
            lastReconciledDate = todayLocalDate().toString()
        )
        walletSettingsDao.upsert(entity)
        return entity
    }

    private fun todayLocalDate(): LocalDate =
        Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

    companion object {
        fun workoutReferenceId(sessionId: Long): String = "workout:$sessionId"
    }
}

private fun CreditLedgerEntity.toDomain(): CreditLedgerEntry = CreditLedgerEntry(
    id = id,
    referenceId = referenceId,
    type = type,
    amountSeconds = amountSeconds,
    balanceAfterSeconds = balanceAfterSeconds,
    activityLabel = activityLabel,
    appPackageName = appPackageName,
    appLabel = appLabel,
    localDate = localDate,
    createdAtEpochMs = createdAtEpochMs,
    note = note
)

private fun WalletSettingsEntity.toDomain(): WalletSettings = WalletSettings(
    dailyWorkoutCapSeconds = dailyWorkoutCapSeconds,
    dailyFocusCapSeconds = dailyFocusCapSeconds,
    dailyEntertainmentCapSeconds = dailyEntertainmentCapSeconds,
    perAppDailyCapSeconds = perAppDailyCapSeconds,
    expirationMode = expirationMode,
    maxCarryOverSeconds = maxCarryOverSeconds,
    dailyOverrideLimit = dailyOverrideLimit,
    focusReward25MinSeconds = focusReward25MinSeconds,
    focusReward45MinSeconds = focusReward45MinSeconds,
    focusReward50MinSeconds = focusReward50MinSeconds,
    focusReward90MinSeconds = focusReward90MinSeconds,
    focusCustomRewardPerMinuteSeconds = focusCustomRewardPerMinuteSeconds,
    lastReconciledDate = lastReconciledDate,
    lastNinetyPercentAlertDate = lastNinetyPercentAlertDate,
    lastExhaustedAlertDate = lastExhaustedAlertDate
)
