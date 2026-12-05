package com.arise.app.data.productivity

import androidx.room.withTransaction
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.db.AriseDatabase
import com.arise.app.data.db.dao.CreditLedgerDao
import com.arise.app.data.db.dao.ProductivityDao
import com.arise.app.data.db.dao.ProgressDao
import com.arise.app.data.db.dao.WalletSettingsDao
import com.arise.app.data.db.entity.CreditLedgerEntity
import com.arise.app.data.db.entity.FocusSessionEntity
import com.arise.app.data.db.entity.RestDayEntity
import com.arise.app.data.db.entity.TaskEntity
import com.arise.app.data.db.entity.WalletSettingsEntity
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.LedgerTransactionType
import com.arise.app.domain.model.RestDay
import com.arise.app.domain.model.TaskPriority
import com.arise.app.domain.model.WalletSettings
import com.arise.app.domain.productivity.FocusRewardCalculator
import com.arise.app.domain.productivity.FocusRewardResult
import com.arise.app.service.timer.FocusTimerController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProductivityRepository @Inject constructor(
    private val database: AriseDatabase,
    private val productivityDao: ProductivityDao,
    private val progressDao: ProgressDao,
    private val creditLedgerDao: CreditLedgerDao,
    private val walletSettingsDao: WalletSettingsDao,
    private val focusTimerController: FocusTimerController,
    private val clock: MonotonicClock
) {
    private val _lastCompletedReward = MutableStateFlow<FocusRewardResult?>(null)
    val lastCompletedReward: StateFlow<FocusRewardResult?> = _lastCompletedReward.asStateFlow()

    fun observeRunningFocusSession(): Flow<FocusSession?> =
        productivityDao.observeRunningFocusSession().map { it?.toDomain() }

    suspend fun getRunningFocusSession(): FocusSession? =
        productivityDao.getRunningFocusSession()?.toDomain()

    fun observeCompletedFocusSessions(): Flow<List<FocusSession>> =
        productivityDao.observeCompletedFocusSessions().map { list -> list.map { it.toDomain() } }

    fun observeAllFocusSessions(): Flow<List<FocusSession>> =
        productivityDao.observeAllFocusSessions().map { list -> list.map { it.toDomain() } }

    fun observeAllTasks(): Flow<List<FocusTask>> =
        productivityDao.observeAllTasks().map { list -> list.map { it.toDomain() } }

    fun observeRestDayToday(): Flow<RestDay?> =
        productivityDao.observeRestDay(todayLocalDate().toString()).map { it?.toDomain() }

    fun clearLastCompletedReward() {
        _lastCompletedReward.value = null
    }

    suspend fun startFocusSession(
        durationMinutes: Int,
        linkedTask: FocusTask?,
        subjectTag: String,
        isStudyMode: Boolean,
        studyBlockedPackages: Set<String>
    ): FocusSession {
        val safeMinutes = durationMinutes.coerceIn(1, 240)
        val durationSeconds = safeMinutes * 60
        val nowWall = clock.wallTimeMs()
        val nowElapsed = clock.elapsedRealtimeMs()
        val endElapsed = nowElapsed + durationSeconds * 1000L
        val todayStr = todayLocalDate().toString()

        val created = database.withTransaction {
            val existing = productivityDao.getRunningFocusSession()
            if (existing != null) return@withTransaction existing.toDomain()

            val entity = FocusSessionEntity(
                startedAtEpochMs = nowWall,
                endedAtEpochMs = null,
                targetDurationSeconds = durationSeconds,
                actualDurationSeconds = 0,
                endElapsedRealtimeMs = endElapsed,
                linkedTaskId = linkedTask?.id,
                linkedTaskTitleSnapshot = linkedTask?.title,
                subjectTag = subjectTag.trim(),
                isStudyMode = isStudyMode,
                studyBlockedPackagesCsv = studyBlockedPackages.joinToString(","),
                status = FocusSessionStatus.RUNNING,
                localDate = todayStr,
                creditedSeconds = 0
            )
            val id = productivityDao.insertFocusSession(entity)
            entity.copy(id = id).toDomain()
        }

        created.endElapsedRealtimeMs?.let {
            focusTimerController.scheduleCompletionAlarm(created.id, it)
        }
        return created
    }

    suspend fun interruptActiveFocusSession() {
        val session = database.withTransaction {
            val running = productivityDao.getRunningFocusSession() ?: return@withTransaction null
            val nowElapsed = clock.elapsedRealtimeMs()
            val remainingSec = running.toDomain().remainingSecondsAt(nowElapsed)
            val actualSec = (running.targetDurationSeconds - remainingSec).coerceAtLeast(0)
            productivityDao.updateFocusSession(
                running.copy(
                    status = FocusSessionStatus.INTERRUPTED,
                    endedAtEpochMs = clock.wallTimeMs(),
                    actualDurationSeconds = actualSec,
                    endElapsedRealtimeMs = null,
                    creditedSeconds = 0
                )
            )
            running.id
        }
        if (session != null) {
            focusTimerController.cancelCompletionAlarm(session)
        }
    }

    suspend fun reconcileActiveFocusIfExpired(): FocusRewardResult? {
        val running = productivityDao.getRunningFocusSession() ?: return null
        val endElapsed = running.endElapsedRealtimeMs ?: return null
        val nowElapsed = clock.elapsedRealtimeMs()

        // Guard against device reboot where elapsedRealtime restarted far below prior end timestamp.
        val maxReasonableRemainingMs = running.targetDurationSeconds * 1000L + 60_000L
        if (endElapsed - nowElapsed > maxReasonableRemainingMs) {
            interruptActiveFocusSession()
            return null
        }

        if (nowElapsed >= endElapsed - 1_000L) {
            return completeFocusSession(running.id, notifyUser = false)
        }
        return null
    }

    suspend fun completeFocusSession(
        sessionId: Long,
        notifyUser: Boolean
    ): FocusRewardResult? {
        val reward = database.withTransaction {
            val entity = productivityDao.getFocusSessionById(sessionId) ?: return@withTransaction null
            if (entity.status != FocusSessionStatus.RUNNING) {
                return@withTransaction null
            }

            val nowWall = clock.wallTimeMs()
            val completedEntity = entity.copy(
                status = FocusSessionStatus.COMPLETED,
                endedAtEpochMs = nowWall,
                actualDurationSeconds = entity.targetDurationSeconds,
                endElapsedRealtimeMs = null
            )
            productivityDao.updateFocusSession(completedEntity)

            val refId = focusReferenceId(sessionId)
            val todayStr = todayLocalDate().toString()
            if (creditLedgerDao.existsByReferenceId(refId)) {
                return@withTransaction FocusRewardResult(
                    sessionId = sessionId,
                    subjectLabel = completedEntity.subjectTag.ifBlank {
                        completedEntity.linkedTaskTitleSnapshot ?: "Focus session"
                    },
                    durationMinutes = (completedEntity.targetDurationSeconds / 60).coerceAtLeast(1),
                    rawRewardSeconds = 0,
                    creditedSeconds = 0,
                    capHit = false,
                    capNotice = "Reward already credited for this focus session.",
                    newBalanceSeconds = creditLedgerDao.getBalanceSeconds(),
                    alreadyCredited = true
                )
            }

            val settings = ensureSettingsInTx()
            val alreadyEarnedFocus = creditLedgerDao.sumByTypeOnDate(
                localDate = todayStr,
                type = LedgerTransactionType.EARN_FOCUS
            )
            val calculated = FocusRewardCalculator.calculate(
                session = completedEntity.toDomain(),
                alreadyEarnedFocusTodaySeconds = alreadyEarnedFocus,
                settings = settings
            ) ?: return@withTransaction null

            val currentBalance = creditLedgerDao.getBalanceSeconds()
            val newBalance = currentBalance + calculated.creditedSeconds
            val insertedRowId = creditLedgerDao.insertAppendOnly(
                CreditLedgerEntity(
                    referenceId = refId,
                    type = LedgerTransactionType.EARN_FOCUS,
                    amountSeconds = calculated.creditedSeconds,
                    balanceAfterSeconds = newBalance,
                    activityLabel = "Focus: ${calculated.subjectLabel} (${calculated.durationMinutes}m)",
                    appPackageName = null,
                    appLabel = null,
                    localDate = todayStr,
                    createdAtEpochMs = nowWall,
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

            productivityDao.updateFocusSession(
                completedEntity.copy(creditedSeconds = calculated.creditedSeconds)
            )
            calculated.copy(newBalanceSeconds = newBalance, alreadyCredited = false)
        }

        if (reward != null && !reward.alreadyCredited) {
            focusTimerController.cancelCompletionAlarm(sessionId)
            _lastCompletedReward.value = reward
            val notifyEnabled = progressDao.getNotificationSettings()?.focusCompleteEnabled ?: true
            if (notifyUser && notifyEnabled) {
                focusTimerController.notifyFocusCompleted(reward)
            }
        }
        return reward
    }

    suspend fun saveTask(
        id: Long = 0L,
        title: String,
        notes: String,
        category: String,
        priority: TaskPriority,
        deadlineDate: String?
    ): Long {
        val now = clock.wallTimeMs()
        return if (id == 0L) {
            productivityDao.insertTask(
                TaskEntity(
                    title = title.trim(),
                    notes = notes.trim(),
                    category = category.trim().ifBlank { "Study" },
                    priority = priority,
                    deadlineDate = deadlineDate?.takeIf { it.isNotBlank() },
                    isCompleted = false,
                    completedAtEpochMs = null,
                    priorityForDate = null,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            )
        } else {
            val existing = productivityDao.getTaskById(id)
            productivityDao.updateTask(
                TaskEntity(
                    id = id,
                    title = title.trim(),
                    notes = notes.trim(),
                    category = category.trim().ifBlank { "Study" },
                    priority = priority,
                    deadlineDate = deadlineDate?.takeIf { it.isNotBlank() },
                    isCompleted = existing?.isCompleted ?: false,
                    completedAtEpochMs = existing?.completedAtEpochMs,
                    priorityForDate = existing?.priorityForDate,
                    createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                    updatedAtEpochMs = now
                )
            )
            id
        }
    }

    suspend fun toggleTaskCompleted(taskId: Long) {
        val existing = productivityDao.getTaskById(taskId) ?: return
        val nextCompleted = !existing.isCompleted
        val now = clock.wallTimeMs()
        productivityDao.updateTask(
            existing.copy(
                isCompleted = nextCompleted,
                completedAtEpochMs = if (nextCompleted) now else null,
                updatedAtEpochMs = now
            )
        )
    }

    /**
     * Toggles whether [taskId] is one of today's 3 daily priorities.
     * Returns false if 3 priorities are already selected for today.
     */
    suspend fun toggleDailyPriority(taskId: Long): Boolean {
        val todayStr = todayLocalDate().toString()
        val now = clock.wallTimeMs()
        return database.withTransaction {
            val task = productivityDao.getTaskById(taskId) ?: return@withTransaction false
            if (task.priorityForDate == todayStr) {
                productivityDao.updateTask(
                    task.copy(priorityForDate = null, updatedAtEpochMs = now)
                )
                return@withTransaction true
            }
            val currentCount = productivityDao.countPrioritiesForDate(todayStr)
            if (currentCount >= 3) {
                return@withTransaction false
            }
            productivityDao.updateTask(
                task.copy(priorityForDate = todayStr, updatedAtEpochMs = now)
            )
            true
        }
    }

    suspend fun deleteTask(taskId: Long) {
        productivityDao.deleteTaskById(taskId)
    }

    suspend fun setRestDayToday(enabled: Boolean, note: String = "Scheduled recovery day") {
        val todayStr = todayLocalDate().toString()
        if (enabled) {
            productivityDao.upsertRestDay(
                RestDayEntity(
                    localDate = todayStr,
                    note = note.trim(),
                    createdAtEpochMs = clock.wallTimeMs()
                )
            )
        } else {
            productivityDao.deleteRestDay(todayStr)
        }
    }

    private suspend fun ensureSettingsInTx(): WalletSettings {
        val existing = walletSettingsDao.get()
        if (existing != null) {
            return WalletSettings(
                dailyWorkoutCapSeconds = existing.dailyWorkoutCapSeconds,
                dailyFocusCapSeconds = existing.dailyFocusCapSeconds,
                dailyEntertainmentCapSeconds = existing.dailyEntertainmentCapSeconds,
                perAppDailyCapSeconds = existing.perAppDailyCapSeconds,
                expirationMode = existing.expirationMode,
                maxCarryOverSeconds = existing.maxCarryOverSeconds,
                dailyOverrideLimit = existing.dailyOverrideLimit,
                focusReward25MinSeconds = existing.focusReward25MinSeconds,
                focusReward45MinSeconds = existing.focusReward45MinSeconds,
                focusReward50MinSeconds = existing.focusReward50MinSeconds,
                focusReward90MinSeconds = existing.focusReward90MinSeconds,
                focusCustomRewardPerMinuteSeconds = existing.focusCustomRewardPerMinuteSeconds,
                lastReconciledDate = existing.lastReconciledDate,
                lastNinetyPercentAlertDate = existing.lastNinetyPercentAlertDate,
                lastExhaustedAlertDate = existing.lastExhaustedAlertDate
            )
        }
        val defaults = WalletSettings()
        walletSettingsDao.upsert(
            WalletSettingsEntity(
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
        )
        return defaults
    }

    private fun todayLocalDate(): LocalDate =
        Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

    companion object {
        fun focusReferenceId(sessionId: Long): String = "focus:$sessionId"
    }
}

private fun FocusSessionEntity.toDomain(): FocusSession = FocusSession(
    id = id,
    startedAtEpochMs = startedAtEpochMs,
    endedAtEpochMs = endedAtEpochMs,
    targetDurationSeconds = targetDurationSeconds,
    actualDurationSeconds = actualDurationSeconds,
    endElapsedRealtimeMs = endElapsedRealtimeMs,
    linkedTaskId = linkedTaskId,
    linkedTaskTitle = linkedTaskTitleSnapshot,
    subjectTag = subjectTag,
    isStudyMode = isStudyMode,
    studyBlockedPackages = studyBlockedPackagesCsv
        .split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .toSet(),
    status = status,
    localDate = localDate,
    creditedSeconds = creditedSeconds
)

private fun TaskEntity.toDomain(): FocusTask = FocusTask(
    id = id,
    title = title,
    notes = notes,
    category = category,
    priority = priority,
    deadlineDate = deadlineDate,
    isCompleted = isCompleted,
    completedAtEpochMs = completedAtEpochMs,
    priorityForDate = priorityForDate,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

private fun RestDayEntity.toDomain(): RestDay = RestDay(
    localDate = localDate,
    note = note,
    createdAtEpochMs = createdAtEpochMs
)
