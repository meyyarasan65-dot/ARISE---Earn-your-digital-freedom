package com.arise.app.data.phase7

import android.content.Context
import androidx.room.withTransaction
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.db.AriseDatabase
import com.arise.app.data.db.dao.BackupDao
import com.arise.app.data.db.dao.GoalWithMilestones
import com.arise.app.data.db.dao.Phase7Dao
import com.arise.app.data.db.dao.ProgressDao
import com.arise.app.data.db.entity.DailyReflectionEntity
import com.arise.app.data.db.entity.GoalEntity
import com.arise.app.data.db.entity.GoalMilestoneEntity
import com.arise.app.data.db.entity.SleepLogEntity
import com.arise.app.data.db.entity.SleepRoutineStepEntity
import com.arise.app.domain.analytics.AnalyticsCalculator
import com.arise.app.domain.analytics.AnalyticsSnapshot
import com.arise.app.domain.model.AppUsageDaily
import com.arise.app.domain.model.CreditLedgerEntry
import com.arise.app.domain.model.DailyReflection
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.Goal
import com.arise.app.domain.model.GoalMilestone
import com.arise.app.domain.model.RestDay
import com.arise.app.domain.model.SleepLogRecord
import com.arise.app.domain.model.SleepRoutineStep
import com.arise.app.domain.model.WorkoutSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Phase7Repository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: AriseDatabase,
    private val phase7Dao: Phase7Dao,
    private val progressDao: ProgressDao,
    private val backupDao: BackupDao,
    private val clock: MonotonicClock
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // --- Reflection Journal ---

    fun observeReflections(): Flow<List<DailyReflection>> =
        progressDao.observeAllReflections().map { rows ->
            rows.map { DailyReflection(it.localDate, it.content, it.updatedAtEpochMs) }
        }

    suspend fun saveReflection(localDate: String, content: String) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            progressDao.deleteReflection(localDate)
        } else {
            progressDao.upsertReflection(
                DailyReflectionEntity(
                    localDate = localDate,
                    content = trimmed,
                    updatedAtEpochMs = clock.wallTimeMs()
                )
            )
        }
    }

    suspend fun deleteReflection(localDate: String) {
        progressDao.deleteReflection(localDate)
    }

    // --- Sleep Routine (Non-medical habit tracker) ---

    fun observeSleepLogs(): Flow<List<SleepLogRecord>> =
        progressDao.observeAllSleepLogs().map { rows ->
            rows.map { SleepLogRecord(it.localDate, it.completed, it.updatedAtEpochMs) }
        }

    fun observeSleepRoutineSteps(): Flow<List<SleepRoutineStep>> =
        phase7Dao.observeSleepRoutineSteps().map { rows ->
            val today = todayLocalDate().toString()
            rows.map {
                SleepRoutineStep(
                    id = it.id,
                    title = it.title,
                    sortOrder = it.sortOrder,
                    isCompletedToday = it.lastCompletedDate == today
                )
            }
        }

    suspend fun ensureDefaultSleepStepsSeeded() {
        if (prefs.getBoolean(KEY_SKIP_SLEEP_SEED, false)) return
        if (phase7Dao.countSleepRoutineSteps() > 0) return
        seedDefaultSleepSteps()
    }

    suspend fun restoreDefaultSleepSteps() {
        setDefaultSleepSeedSuppressed(false)
        if (phase7Dao.countSleepRoutineSteps() == 0) {
            seedDefaultSleepSteps()
        }
    }

    fun setDefaultSleepSeedSuppressed(suppressed: Boolean) {
        prefs.edit().putBoolean(KEY_SKIP_SLEEP_SEED, suppressed).apply()
    }

    private suspend fun seedDefaultSleepSteps() {
        val now = clock.wallTimeMs()
        phase7Dao.insertSleepRoutineSteps(
            listOf(
                SleepRoutineStepEntity(
                    title = "Put phone on charger away from bed",
                    sortOrder = 0,
                    lastCompletedDate = null,
                    createdAtEpochMs = now
                ),
                SleepRoutineStepEntity(
                    title = "Set tomorrow's top 3 priorities",
                    sortOrder = 1,
                    lastCompletedDate = null,
                    createdAtEpochMs = now
                ),
                SleepRoutineStepEntity(
                    title = "Dim room lights 30 minutes before bedtime",
                    sortOrder = 2,
                    lastCompletedDate = null,
                    createdAtEpochMs = now
                )
            )
        )
    }

    suspend fun addSleepRoutineStep(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val existingCount = phase7Dao.countSleepRoutineSteps()
        phase7Dao.insertSleepRoutineStep(
            SleepRoutineStepEntity(
                title = clean,
                sortOrder = existingCount,
                lastCompletedDate = null,
                createdAtEpochMs = clock.wallTimeMs()
            )
        )
    }

    suspend fun toggleSleepStepToday(stepId: Long, doneToday: Boolean) {
        val today = todayLocalDate().toString()
        val current = database.withTransaction {
            val steps = backupDao.getAllSleepRoutineSteps()
            steps.firstOrNull { it.id == stepId }
        } ?: return
        phase7Dao.updateSleepRoutineStep(
            current.copy(lastCompletedDate = if (doneToday) today else null)
        )
    }

    suspend fun deleteSleepRoutineStep(stepId: Long) {
        phase7Dao.deleteSleepRoutineStep(stepId)
    }

    suspend fun setSleepCompletedForDate(localDate: String, completed: Boolean) {
        progressDao.upsertSleepLog(
            SleepLogEntity(
                localDate = localDate,
                completed = completed,
                updatedAtEpochMs = clock.wallTimeMs()
            )
        )
    }

    // --- Goals with Milestones ---

    fun observeGoals(): Flow<List<Goal>> =
        phase7Dao.observeGoalsWithMilestones().map { list -> list.map { it.toDomain() } }

    suspend fun saveGoal(
        goalId: Long,
        title: String,
        description: String,
        category: String,
        targetDate: String?,
        milestoneTitles: List<String>
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val cleanMilestones = milestoneTitles.map { it.trim() }.filter { it.isNotEmpty() }
        val now = clock.wallTimeMs()

        database.withTransaction {
            val existing = if (goalId > 0L) phase7Dao.getGoalWithMilestones(goalId) else null
            val existingDoneByTitle = existing?.milestones
                ?.associate { it.title.lowercase() to (it.isCompleted to it.completedAtEpochMs) }
                .orEmpty()

            val targetGoalId = if (existing == null) {
                phase7Dao.insertGoal(
                    GoalEntity(
                        title = cleanTitle,
                        description = description.trim(),
                        category = category.trim().ifBlank { "Discipline" },
                        targetDate = targetDate?.trim()?.ifBlank { null },
                        isCompleted = false,
                        completedAtEpochMs = null,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    )
                )
            } else {
                val allDone = cleanMilestones.isNotEmpty() && cleanMilestones.all { m ->
                    existingDoneByTitle[m.lowercase()]?.first == true
                }
                val isDone = if (cleanMilestones.isEmpty()) existing.goal.isCompleted else allDone
                phase7Dao.updateGoal(
                    existing.goal.copy(
                        title = cleanTitle,
                        description = description.trim(),
                        category = category.trim().ifBlank { "Discipline" },
                        targetDate = targetDate?.trim()?.ifBlank { null },
                        isCompleted = isDone,
                        completedAtEpochMs = if (isDone) existing.goal.completedAtEpochMs ?: now else null,
                        updatedAtEpochMs = now
                    )
                )
                phase7Dao.deleteMilestonesForGoal(existing.goal.id)
                existing.goal.id
            }

            if (cleanMilestones.isNotEmpty()) {
                val milestoneEntities = cleanMilestones.mapIndexed { idx, label ->
                    val prev = existingDoneByTitle[label.lowercase()]
                    val wasDone = prev?.first == true
                    GoalMilestoneEntity(
                        goalId = targetGoalId,
                        title = label,
                        sortOrder = idx,
                        isCompleted = wasDone,
                        completedAtEpochMs = if (wasDone) prev?.second ?: now else null
                    )
                }
                phase7Dao.insertMilestones(milestoneEntities)
            }
        }
    }

    suspend fun toggleMilestone(milestoneId: Long) {
        val now = clock.wallTimeMs()
        database.withTransaction {
            val milestone = phase7Dao.getMilestoneById(milestoneId) ?: return@withTransaction
            val nextDone = !milestone.isCompleted
            phase7Dao.updateMilestone(
                milestone.copy(
                    isCompleted = nextDone,
                    completedAtEpochMs = if (nextDone) now else null
                )
            )
            val parent = phase7Dao.getGoalWithMilestones(milestone.goalId) ?: return@withTransaction
            val allDone = parent.milestones.isNotEmpty() && parent.milestones.all {
                if (it.id == milestoneId) nextDone else it.isCompleted
            }
            phase7Dao.updateGoal(
                parent.goal.copy(
                    isCompleted = allDone,
                    completedAtEpochMs = if (allDone) parent.goal.completedAtEpochMs ?: now else null,
                    updatedAtEpochMs = now
                )
            )
        }
    }

    suspend fun toggleGoalCompleted(goalId: Long) {
        val now = clock.wallTimeMs()
        database.withTransaction {
            val parent = phase7Dao.getGoalWithMilestones(goalId) ?: return@withTransaction
            val nextDone = !parent.goal.isCompleted
            phase7Dao.updateGoal(
                parent.goal.copy(
                    isCompleted = nextDone,
                    completedAtEpochMs = if (nextDone) now else null,
                    updatedAtEpochMs = now
                )
            )
        }
    }

    suspend fun deleteGoal(goalId: Long) {
        phase7Dao.deleteGoal(goalId)
    }

    // --- On-Demand Analytics (Battery rule: computed only when requested) ---

    suspend fun loadAnalyticsSnapshot(windowDays: Int): AnalyticsSnapshot =
        withContext(Dispatchers.IO) {
            val zone = ZoneId.systemDefault()
            val today = Instant.ofEpochMilli(clock.wallTimeMs()).atZone(zone).toLocalDate()
            database.withTransaction {
                val workouts = backupDao.getAllWorkoutSessions().map {
                    WorkoutSession(
                        id = it.id,
                        title = it.title,
                        routineId = it.routineId,
                        status = it.status,
                        startedAtEpochMs = it.startedAtEpochMs,
                        endedAtEpochMs = it.endedAtEpochMs,
                        activeDurationSeconds = it.activeDurationSeconds,
                        lastResumedElapsedMs = it.lastResumedElapsedMs,
                        accumulatedBeforeResumeSeconds = it.accumulatedBeforeResumeSeconds,
                        notes = it.notes
                    )
                }
                val focusSessions = backupDao.getAllFocusSessions().map {
                    FocusSession(
                        id = it.id,
                        startedAtEpochMs = it.startedAtEpochMs,
                        endedAtEpochMs = it.endedAtEpochMs,
                        targetDurationSeconds = it.targetDurationSeconds,
                        actualDurationSeconds = it.actualDurationSeconds,
                        endElapsedRealtimeMs = it.endElapsedRealtimeMs,
                        linkedTaskId = it.linkedTaskId,
                        linkedTaskTitle = it.linkedTaskTitleSnapshot,
                        subjectTag = it.subjectTag,
                        isStudyMode = it.isStudyMode,
                        status = it.status,
                        localDate = it.localDate,
                        creditedSeconds = it.creditedSeconds
                    )
                }
                val ledger = backupDao.getAllCreditLedger().map {
                    CreditLedgerEntry(
                        id = it.id,
                        referenceId = it.referenceId,
                        type = it.type,
                        amountSeconds = it.amountSeconds,
                        balanceAfterSeconds = it.balanceAfterSeconds,
                        activityLabel = it.activityLabel,
                        appPackageName = it.appPackageName,
                        appLabel = it.appLabel,
                        localDate = it.localDate,
                        createdAtEpochMs = it.createdAtEpochMs,
                        note = it.note
                    )
                }
                val appUsage = backupDao.getAllAppUsageDaily().map {
                    AppUsageDaily(
                        packageName = it.packageName,
                        appLabel = it.appLabel,
                        localDate = it.localDate,
                        foregroundSeconds = it.foregroundSeconds,
                        launchCount = it.launchCount,
                        lastUsedEpochMs = it.lastUsedEpochMs
                    )
                }
                val restDays = backupDao.getAllRestDays().map {
                    RestDay(it.localDate, it.note, it.createdAtEpochMs)
                }
                val tasks = backupDao.getAllTasks().map {
                    FocusTask(
                        id = it.id,
                        title = it.title,
                        notes = it.notes,
                        category = it.category,
                        priority = it.priority,
                        deadlineDate = it.deadlineDate,
                        isCompleted = it.isCompleted,
                        completedAtEpochMs = it.completedAtEpochMs,
                        priorityForDate = it.priorityForDate,
                        createdAtEpochMs = it.createdAtEpochMs,
                        updatedAtEpochMs = it.updatedAtEpochMs
                    )
                }
                val sleepLogs = backupDao.getAllSleepLogs().map {
                    SleepLogRecord(it.localDate, it.completed, it.updatedAtEpochMs)
                }

                AnalyticsCalculator.calculate(
                    today = today,
                    windowDays = windowDays,
                    workouts = workouts,
                    focusSessions = focusSessions,
                    ledgerEntries = ledger,
                    appUsage = appUsage,
                    restDays = restDays,
                    tasks = tasks,
                    sleepLogs = sleepLogs,
                    zoneId = zone
                )
            }
        }

    private fun todayLocalDate(): LocalDate =
        Instant.ofEpochMilli(clock.wallTimeMs()).atZone(ZoneId.systemDefault()).toLocalDate()

    private fun GoalWithMilestones.toDomain(): Goal = Goal(
        id = goal.id,
        title = goal.title,
        description = goal.description,
        category = goal.category,
        targetDate = goal.targetDate,
        isCompleted = goal.isCompleted,
        completedAtEpochMs = goal.completedAtEpochMs,
        milestones = milestones.sortedBy { it.sortOrder }.map { m ->
            GoalMilestone(
                id = m.id,
                goalId = m.goalId,
                title = m.title,
                sortOrder = m.sortOrder,
                isCompleted = m.isCompleted,
                completedAtEpochMs = m.completedAtEpochMs
            )
        }
    )

    private companion object {
        const val PREFS_NAME = "arise_phase7_prefs"
        const val KEY_SKIP_SLEEP_SEED = "skip_default_sleep_seed"
    }
}
