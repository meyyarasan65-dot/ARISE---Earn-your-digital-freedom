package com.arise.app.data.enforcement

import androidx.room.withTransaction
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.apps.InstalledAppsRepository
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.data.db.AriseDatabase
import com.arise.app.data.db.dao.CreditLedgerDao
import com.arise.app.data.db.dao.EnforcementDao
import com.arise.app.data.db.dao.WalletSettingsDao
import com.arise.app.data.db.entity.AppUsageDailyEntity
import com.arise.app.data.db.entity.CreditLedgerEntity
import com.arise.app.data.db.entity.ManualOverrideEntity
import com.arise.app.data.db.entity.RestrictedAppEntity
import com.arise.app.data.db.entity.StudyWhitelistAppEntity
import com.arise.app.data.db.entity.WalletSettingsEntity
import com.arise.app.domain.blocker.EssentialWhitelist
import com.arise.app.domain.blocker.PendingFlushBatch
import com.arise.app.domain.model.AppUsageDaily
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.ManualOverrideRecord
import com.arise.app.domain.model.RestrictedApp
import com.arise.app.domain.model.RestrictedAppCategory
import com.arise.app.domain.model.StudyWhitelistApp
import com.arise.app.domain.model.WalletSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

sealed interface OverrideGrantResult {
    data class Success(val expiresAtElapsedMs: Long, val newBalanceSeconds: Int) : OverrideGrantResult
    data object LimitReached : OverrideGrantResult
    data object InvalidInput : OverrideGrantResult
}

@Singleton
class EnforcementRepository @Inject constructor(
    private val database: AriseDatabase,
    private val enforcementDao: EnforcementDao,
    private val creditLedgerDao: CreditLedgerDao,
    private val walletSettingsDao: WalletSettingsDao,
    private val installedAppsRepository: InstalledAppsRepository,
    private val preferencesRepository: BlockerPreferencesRepository,
    private val clock: MonotonicClock
) {
    private val activeOverridesInMemory = ConcurrentHashMap<String, Long>()

    fun observeRestrictedApps(): Flow<List<RestrictedApp>> =
        enforcementDao.observeRestrictedApps().map { list -> list.map { it.toDomain() } }

    suspend fun getRestrictedApps(): List<RestrictedApp> =
        enforcementDao.getRestrictedApps().map { it.toDomain() }

    fun observeStudyWhitelist(): Flow<List<StudyWhitelistApp>> =
        enforcementDao.observeStudyWhitelist().map { list -> list.map { it.toDomain() } }

    suspend fun getStudyWhitelist(): List<StudyWhitelistApp> =
        enforcementDao.getStudyWhitelist().map { it.toDomain() }

    fun observeRecentUsage(days: Int = 7): Flow<List<AppUsageDaily>> {
        val fromDate = todayLocalDate().minusDays((days - 1).coerceAtLeast(0).toLong()).toString()
        return enforcementDao.observeUsageFromDate(fromDate).map { rows ->
            rows.map { it.toDomain() }
        }
    }

    fun observeTodayOverrides(): Flow<List<ManualOverrideRecord>> =
        enforcementDao.observeOverridesOnDate(todayLocalDate().toString())
            .map { rows -> rows.map { it.toDomain() } }

    fun observeRecentOverrides(): Flow<List<ManualOverrideRecord>> =
        enforcementDao.observeRecentOverrides().map { rows -> rows.map { it.toDomain() } }

    /**
     * One-time migration helper for users upgrading from Phase 0 SharedPreferences target apps.
     */
    suspend fun importLegacyPhase0RestrictedAppsIfNeeded() {
        val legacyPackages = preferencesRepository.config.value.restrictedPackages
        if (legacyPackages.isEmpty()) return
        if (enforcementDao.getRestrictedApps().isNotEmpty()) return

        val dynamicEssentials = installedAppsRepository.resolveDynamicEssentialPackages()
        val now = clock.wallTimeMs()
        database.withTransaction {
            if (enforcementDao.getRestrictedApps().isNotEmpty()) return@withTransaction
            for (pkg in legacyPackages) {
                if (!EssentialWhitelist.isEssential(pkg, dynamicEssentials)) {
                    enforcementDao.upsertRestrictedApp(
                        RestrictedAppEntity(
                            packageName = pkg,
                            appLabel = installedAppsRepository.getAppLabel(pkg),
                            category = RestrictedAppCategory.OTHER,
                            perAppDailyCapSeconds = null,
                            addedAtEpochMs = now
                        )
                    )
                }
            }
        }
    }

    suspend fun addOrUpdateRestrictedApp(
        packageName: String,
        appLabel: String,
        category: RestrictedAppCategory,
        perAppDailyCapSeconds: Int?
    ) {
        val dynamicEssentials = installedAppsRepository.resolveDynamicEssentialPackages()
        val studyWhitelisted = enforcementDao.getStudyWhitelist().map { it.packageName }.toSet()
        if (EssentialWhitelist.isEssential(packageName, dynamicEssentials + studyWhitelisted)) {
            return
        }
        enforcementDao.upsertRestrictedApp(
            RestrictedAppEntity(
                packageName = packageName,
                appLabel = appLabel,
                category = category,
                perAppDailyCapSeconds = perAppDailyCapSeconds?.takeIf { it > 0 },
                addedAtEpochMs = clock.wallTimeMs()
            )
        )
    }

    suspend fun removeRestrictedApp(packageName: String) {
        enforcementDao.deleteRestrictedApp(packageName)
    }

    suspend fun addToStudyWhitelist(packageName: String, appLabel: String) {
        database.withTransaction {
            enforcementDao.upsertStudyWhitelistApp(
                StudyWhitelistAppEntity(
                    packageName = packageName,
                    appLabel = appLabel,
                    addedAtEpochMs = clock.wallTimeMs()
                )
            )
            // Essential / study apps can never remain in restricted list.
            enforcementDao.deleteRestrictedApp(packageName)
        }
    }

    suspend fun removeFromStudyWhitelist(packageName: String) {
        enforcementDao.deleteStudyWhitelistApp(packageName)
    }

    suspend fun getAppUsageTodaySeconds(packageName: String): Int {
        val row = enforcementDao.getUsageForAppOnDate(packageName, todayLocalDate().toString())
        return row?.foregroundSeconds ?: 0
    }

    suspend fun getSpentTodaySeconds(): Int {
        val todayStr = todayLocalDate().toString()
        val spentApps = -creditLedgerDao.sumByTypeOnDate(todayStr, LedgerTransactionType.SPEND_APP)
        val overrideDebt = -creditLedgerDao.sumByTypeOnDate(todayStr, LedgerTransactionType.OVERRIDE_DEBT)
        return (spentApps + overrideDebt).coerceAtLeast(0)
    }

    suspend fun getActiveOverrideExpiryElapsed(packageName: String): Long? {
        val nowElapsed = clock.elapsedRealtimeMs()
        val cachedExpiry = activeOverridesInMemory[packageName]
        if (cachedExpiry != null) {
            if (cachedExpiry > nowElapsed) {
                return cachedExpiry
            } else {
                activeOverridesInMemory.remove(packageName, cachedExpiry)
            }
        }

        val latest = enforcementDao.getLatestOverrideForApp(packageName) ?: return null
        // If device rebooted since override was granted, elapsedRealtime restarted near 0; ignore stale future.
        val maxReasonableExpiry = nowElapsed + latest.durationSeconds * 1000L + 60_000L
        return if (latest.expiresAtElapsedMs in (nowElapsed + 1)..maxReasonableExpiry) {
            activeOverridesInMemory[packageName] = latest.expiresAtElapsedMs
            latest.expiresAtElapsedMs
        } else {
            null
        }
    }

    fun hasActiveOverrideInMemory(packageName: String): Boolean {
        val expiry = activeOverridesInMemory[packageName] ?: return false
        val now = clock.elapsedRealtimeMs()
        if (expiry > now) return true
        activeOverridesInMemory.remove(packageName, expiry)
        return false
    }

    suspend fun getTodayOverrideQuota(): Pair<Int, Int> {
        val todayStr = todayLocalDate().toString()
        val used = enforcementDao.countOverridesOnDate(todayStr)
        val limit = walletSettingsDao.get()?.dailyOverrideLimit ?: WalletSettings.DEFAULT_DAILY_OVERRIDE_LIMIT
        return used to limit.coerceAtLeast(0)
    }

    suspend fun flushUsageAndSpendBatch(batch: PendingFlushBatch) {
        if (batch.isEmpty) return
        val todayStr = todayLocalDate().toString()
        val nowWall = clock.wallTimeMs()

        database.withTransaction {
            for (usage in batch.usageDeltas) {
                enforcementDao.accumulateUsageDelta(
                    packageName = usage.packageName,
                    appLabel = usage.appLabel,
                    localDate = todayStr,
                    addedSeconds = usage.foregroundSeconds,
                    addedLaunches = usage.launchCount,
                    lastUsedEpochMs = usage.lastUsedEpochMs
                )
            }

            for ((index, spend) in batch.spendDeltas.withIndex()) {
                if (spend.secondsToSpend <= 0) continue
                val currentBalance = creditLedgerDao.getBalanceSeconds()
                val actualSpend = spend.secondsToSpend.coerceAtMost(currentBalance.coerceAtLeast(0))
                if (actualSpend <= 0) continue

                val newBalance = currentBalance - actualSpend
                creditLedgerDao.insertAppendOnly(
                    CreditLedgerEntity(
                        referenceId = "spend:${spend.packageName}:$nowWall:$index",
                        type = LedgerTransactionType.SPEND_APP,
                        amountSeconds = -actualSpend,
                        balanceAfterSeconds = newBalance,
                        activityLabel = "Used ${spend.appLabel}",
                        appPackageName = spend.packageName,
                        appLabel = spend.appLabel,
                        localDate = todayStr,
                        createdAtEpochMs = nowWall,
                        note = ""
                    )
                )
            }
        }
    }

    suspend fun grantManualOverride(
        packageName: String,
        appLabel: String,
        durationSeconds: Int,
        reason: String
    ): OverrideGrantResult {
        val trimmedReason = reason.trim()
        if (packageName.isBlank() || trimmedReason.isBlank() || durationSeconds <= 0) {
            return OverrideGrantResult.InvalidInput
        }

        val todayStr = todayLocalDate().toString()
        val nowWall = clock.wallTimeMs()
        val expiresAtElapsed = clock.elapsedRealtimeMs() + durationSeconds * 1000L

        return database.withTransaction {
            val settings = ensureSettingsInTx()
            val usedToday = enforcementDao.countOverridesOnDate(todayStr)
            if (usedToday >= settings.dailyOverrideLimit) {
                return@withTransaction OverrideGrantResult.LimitReached
            }

            val overrideId = enforcementDao.insertOverride(
                ManualOverrideEntity(
                    packageName = packageName,
                    appLabel = appLabel,
                    localDate = todayStr,
                    durationSeconds = durationSeconds,
                    reason = trimmedReason,
                    grantedAtEpochMs = nowWall,
                    expiresAtElapsedMs = expiresAtElapsed
                )
            )

            val currentBalance = creditLedgerDao.getBalanceSeconds()
            val newBalance = currentBalance - durationSeconds
            creditLedgerDao.insertAppendOnly(
                CreditLedgerEntity(
                    referenceId = "override:$overrideId",
                    type = LedgerTransactionType.OVERRIDE_DEBT,
                    amountSeconds = -durationSeconds,
                    balanceAfterSeconds = newBalance,
                    activityLabel = "Override: $appLabel",
                    appPackageName = packageName,
                    appLabel = appLabel,
                    localDate = todayStr,
                    createdAtEpochMs = nowWall,
                    note = "Reason: $trimmedReason"
                )
            )

            activeOverridesInMemory[packageName] = expiresAtElapsed

            OverrideGrantResult.Success(
                expiresAtElapsedMs = expiresAtElapsed,
                newBalanceSeconds = newBalance
            )
        }
    }

    suspend fun markNinetyPercentAlertSent(todayStr: String) {
        database.withTransaction {
            val current = ensureSettingsInTx()
            walletSettingsDao.upsert(current.copy(lastNinetyPercentAlertDate = todayStr))
        }
    }

    suspend fun markExhaustedAlertSent(todayStr: String) {
        database.withTransaction {
            val current = ensureSettingsInTx()
            walletSettingsDao.upsert(current.copy(lastExhaustedAlertDate = todayStr))
        }
    }

    private suspend fun ensureSettingsInTx(): WalletSettingsEntity {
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
            dailyOverrideLimit = defaults.dailyOverrideLimit,
            focusReward25MinSeconds = defaults.focusReward25MinSeconds,
            focusReward45MinSeconds = defaults.focusReward45MinSeconds,
            focusReward50MinSeconds = defaults.focusReward50MinSeconds,
            focusReward90MinSeconds = defaults.focusReward90MinSeconds,
            focusCustomRewardPerMinuteSeconds = defaults.focusCustomRewardPerMinuteSeconds,
            lastReconciledDate = todayLocalDate().toString(),
            lastNinetyPercentAlertDate = null,
            lastExhaustedAlertDate = null
        )
        walletSettingsDao.upsert(entity)
        return entity
    }

    private fun todayLocalDate(): LocalDate =
        Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
}

private fun RestrictedAppEntity.toDomain() = RestrictedApp(
    packageName = packageName,
    appLabel = appLabel,
    category = category,
    perAppDailyCapSeconds = perAppDailyCapSeconds,
    addedAtEpochMs = addedAtEpochMs
)

private fun StudyWhitelistAppEntity.toDomain() = StudyWhitelistApp(
    packageName = packageName,
    appLabel = appLabel,
    addedAtEpochMs = addedAtEpochMs
)

private fun AppUsageDailyEntity.toDomain() = AppUsageDaily(
    packageName = packageName,
    appLabel = appLabel,
    localDate = localDate,
    foregroundSeconds = foregroundSeconds,
    launchCount = launchCount,
    lastUsedEpochMs = lastUsedEpochMs
)

private fun ManualOverrideEntity.toDomain() = ManualOverrideRecord(
    id = id,
    packageName = packageName,
    appLabel = appLabel,
    localDate = localDate,
    durationSeconds = durationSeconds,
    reason = reason,
    grantedAtEpochMs = grantedAtEpochMs,
    expiresAtElapsedMs = expiresAtElapsedMs
)
