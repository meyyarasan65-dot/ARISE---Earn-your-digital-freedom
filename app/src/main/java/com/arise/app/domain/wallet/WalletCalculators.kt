package com.arise.app.domain.wallet

import com.arise.app.domain.model.CreditLedgerEntry
import com.arise.app.domain.model.Exercise
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.ExpirationMode
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.model.WorkoutSessionStatus
import com.arise.app.domain.model.WorkoutSessionWithSets
import java.time.LocalDate
import java.util.Locale

data class ExerciseRewardLine(
    val exerciseName: String,
    val trackingType: ExerciseTrackingType,
    val totalUnits: Int,
    val rateSecondsPerUnit: Int,
    val rawCreditSeconds: Int
)

data class WorkoutRewardResult(
    val sessionId: Long,
    val workoutTitle: String,
    val lines: List<ExerciseRewardLine>,
    val rawTotalSeconds: Int,
    val creditedSeconds: Int,
    val capHit: Boolean,
    val capNotice: String?,
    val newBalanceSeconds: Int,
    val alreadyCredited: Boolean = false
)

data class ExpiryCalculation(
    val shouldUpdateReconciledDate: Boolean,
    val expiryAmountSeconds: Int,
    val activityLabel: String,
    val note: String
)

object CreditFormatters {
    fun formatSeconds(seconds: Int): String {
        val sign = if (seconds < 0) "-" else ""
        val abs = kotlin.math.abs(seconds)
        val mins = abs / 60
        val secs = abs % 60
        return String.format(Locale.US, "%s%dm %02ds", sign, mins, secs)
    }

    fun formatSignedDelta(amountSeconds: Int): String {
        val prefix = if (amountSeconds > 0) "+" else if (amountSeconds < 0) "-" else ""
        val abs = kotlin.math.abs(amountSeconds)
        val mins = abs / 60
        val secs = abs % 60
        return String.format(Locale.US, "%s%dm %02ds", prefix, mins, secs)
    }
}

object WorkoutRewardCalculator {

    fun calculate(
        sessionWithSets: WorkoutSessionWithSets,
        exercisesById: Map<Long, Exercise>,
        alreadyEarnedWorkoutTodaySeconds: Int,
        settings: WalletSettings
    ): WorkoutRewardResult? {
        if (sessionWithSets.session.status != WorkoutSessionStatus.COMPLETED) return null
        if (sessionWithSets.sets.isEmpty()) return null

        val grouped = linkedMapOf<String, MutableList<com.arise.app.domain.model.WorkoutSet>>()
        for (set in sessionWithSets.sets) {
            val key = "${set.exerciseId ?: -1L}|${set.exerciseName}|${set.trackingType.name}"
            grouped.getOrPut(key) { mutableListOf() }.add(set)
        }

        val lines = grouped.values.map { sets ->
            val first = sets.first()
            val totalUnits = sets.sumOf { it.repsOrSeconds }
            val rate = first.exerciseId?.let { exercisesById[it]?.creditSecondsPerUnit }
                ?: Exercise.DEFAULT_CREDIT_SECONDS_PER_UNIT
            ExerciseRewardLine(
                exerciseName = first.exerciseName,
                trackingType = first.trackingType,
                totalUnits = totalUnits,
                rateSecondsPerUnit = rate.coerceAtLeast(0),
                rawCreditSeconds = totalUnits * rate.coerceAtLeast(0)
            )
        }

        val rawTotal = lines.sumOf { it.rawCreditSeconds }
        val remainingCap = (settings.dailyWorkoutCapSeconds - alreadyEarnedWorkoutTodaySeconds)
            .coerceAtLeast(0)
        val credited = minOf(rawTotal, remainingCap)
        val capHit = rawTotal > remainingCap

        val capNotice = if (capHit) {
            val capMin = settings.dailyWorkoutCapSeconds / 60
            if (credited == 0) {
                "Daily workout cap (${capMin}m) already reached today."
            } else {
                "Daily workout cap (${capMin}m) reached — credited ${CreditFormatters.formatSeconds(credited)} of ${CreditFormatters.formatSeconds(rawTotal)}."
            }
        } else {
            null
        }

        return WorkoutRewardResult(
            sessionId = sessionWithSets.session.id,
            workoutTitle = sessionWithSets.session.title,
            lines = lines,
            rawTotalSeconds = rawTotal,
            creditedSeconds = credited,
            capHit = capHit,
            capNotice = capNotice,
            newBalanceSeconds = 0
        )
    }
}

object ExpiryCalculator {

    fun calculate(
        currentBalanceSeconds: Int,
        settings: WalletSettings,
        today: LocalDate
    ): ExpiryCalculation {
        val lastDate = settings.lastReconciledDate?.let { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull()
        }
        if (lastDate == null) {
            return ExpiryCalculation(
                shouldUpdateReconciledDate = true,
                expiryAmountSeconds = 0,
                activityLabel = "",
                note = ""
            )
        }
        if (!today.isAfter(lastDate)) {
            return ExpiryCalculation(
                shouldUpdateReconciledDate = false,
                expiryAmountSeconds = 0,
                activityLabel = "",
                note = ""
            )
        }

        return when (settings.expirationMode) {
            ExpirationMode.MIDNIGHT_RESET -> {
                if (currentBalanceSeconds > 0) {
                    ExpiryCalculation(
                        shouldUpdateReconciledDate = true,
                        expiryAmountSeconds = currentBalanceSeconds,
                        activityLabel = "Midnight reset",
                        note = "Balance reset to 0m 00s at midnight."
                    )
                } else {
                    ExpiryCalculation(
                        shouldUpdateReconciledDate = true,
                        expiryAmountSeconds = 0,
                        activityLabel = "",
                        note = ""
                    )
                }
            }
            ExpirationMode.CAPPED_CARRY_OVER -> {
                val cap = settings.maxCarryOverSeconds.coerceAtLeast(0)
                if (currentBalanceSeconds > cap) {
                    val excess = currentBalanceSeconds - cap
                    ExpiryCalculation(
                        shouldUpdateReconciledDate = true,
                        expiryAmountSeconds = excess,
                        activityLabel = "Carry-over cap expiry",
                        note = "Capped carry-over at ${CreditFormatters.formatSeconds(cap)}."
                    )
                } else {
                    ExpiryCalculation(
                        shouldUpdateReconciledDate = true,
                        expiryAmountSeconds = 0,
                        activityLabel = "",
                        note = ""
                    )
                }
            }
        }
    }
}

/**
 * Pure-Kotlin append-only ledger rule verifier used by unit tests and aligned 1:1 with
 * CreditLedgerDao's SQLite constraints (sum-of-rows balance, unique referenceId, caps, expiry).
 */
class InMemoryLedgerEngine(
    private var settings: WalletSettings = WalletSettings()
) {
    private val entries = mutableListOf<CreditLedgerEntry>()
    private val referenceIds = mutableSetOf<String>()
    private var nextId = 1L

    fun settings(): WalletSettings = settings

    fun updateSettings(newSettings: WalletSettings) {
        settings = newSettings
    }

    fun balanceSeconds(): Int = entries.sumOf { it.amountSeconds }

    fun entries(): List<CreditLedgerEntry> = entries.toList()

    fun earnedOnDate(localDate: LocalDate, type: LedgerTransactionType? = null): Int {
        val dateStr = localDate.toString()
        return entries
            .filter {
                it.localDate == dateStr &&
                    it.amountSeconds > 0 &&
                    (type == null || it.type == type)
            }
            .sumOf { it.amountSeconds }
    }

    fun appendRaw(
        referenceId: String,
        type: LedgerTransactionType,
        amountSeconds: Int,
        activityLabel: String,
        localDate: LocalDate,
        epochMs: Long,
        appPackageName: String? = null,
        appLabel: String? = null,
        note: String = ""
    ): Boolean {
        if (!referenceIds.add(referenceId)) return false
        val newBalance = balanceSeconds() + amountSeconds
        entries.add(
            CreditLedgerEntry(
                id = nextId++,
                referenceId = referenceId,
                type = type,
                amountSeconds = amountSeconds,
                balanceAfterSeconds = newBalance,
                activityLabel = activityLabel,
                appPackageName = appPackageName,
                appLabel = appLabel,
                localDate = localDate.toString(),
                createdAtEpochMs = epochMs,
                note = note
            )
        )
        return true
    }

    fun awardWorkout(
        sessionWithSets: WorkoutSessionWithSets,
        exercisesById: Map<Long, Exercise>,
        today: LocalDate,
        nowEpochMs: Long
    ): WorkoutRewardResult? {
        val refId = "workout:${sessionWithSets.session.id}"
        if (refId in referenceIds) {
            return WorkoutRewardResult(
                sessionId = sessionWithSets.session.id,
                workoutTitle = sessionWithSets.session.title,
                lines = emptyList(),
                rawTotalSeconds = 0,
                creditedSeconds = 0,
                capHit = false,
                capNotice = "Reward already credited for this workout.",
                newBalanceSeconds = balanceSeconds(),
                alreadyCredited = true
            )
        }
        val alreadyEarned = earnedOnDate(today, LedgerTransactionType.EARN_WORKOUT)
        val preview = WorkoutRewardCalculator.calculate(
            sessionWithSets = sessionWithSets,
            exercisesById = exercisesById,
            alreadyEarnedWorkoutTodaySeconds = alreadyEarned,
            settings = settings
        ) ?: return null

        val inserted = appendRaw(
            referenceId = refId,
            type = LedgerTransactionType.EARN_WORKOUT,
            amountSeconds = preview.creditedSeconds,
            activityLabel = "Workout: ${preview.workoutTitle}",
            localDate = today,
            epochMs = nowEpochMs,
            note = preview.capNotice.orEmpty()
        )
        return preview.copy(
            newBalanceSeconds = balanceSeconds(),
            alreadyCredited = !inserted
        )
    }

    fun reconcileExpiry(today: LocalDate, nowEpochMs: Long): Int {
        val calc = ExpiryCalculator.calculate(balanceSeconds(), settings, today)
        if (calc.expiryAmountSeconds > 0) {
            appendRaw(
                referenceId = "expiry:$today",
                type = LedgerTransactionType.EXPIRY,
                amountSeconds = -calc.expiryAmountSeconds,
                activityLabel = calc.activityLabel,
                localDate = today,
                epochMs = nowEpochMs,
                note = calc.note
            )
        }
        if (calc.shouldUpdateReconciledDate) {
            settings = settings.copy(lastReconciledDate = today.toString())
        }
        return calc.expiryAmountSeconds
    }
}
