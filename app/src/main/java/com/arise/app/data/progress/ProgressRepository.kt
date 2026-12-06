package com.arise.app.data.progress

import android.content.Context
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.db.dao.ProductivityDao
import com.arise.app.data.db.dao.ProgressDao
import com.arise.app.data.db.entity.DailyReflectionEntity
import com.arise.app.data.db.entity.NotificationSettingsEntity
import com.arise.app.data.db.entity.SleepLogEntity
import com.arise.app.data.training.ExerciseRepository
import com.arise.app.data.training.WorkoutRepository
import com.arise.app.domain.model.FocusSession
import com.arise.app.domain.model.FocusSessionStatus
import com.arise.app.domain.model.FocusTask
import com.arise.app.domain.model.LevelMilestone
import com.arise.app.domain.model.NotificationPreferences
import com.arise.app.domain.model.PersonalRecord
import com.arise.app.domain.model.RestDay
import com.arise.app.domain.model.WorkoutSessionWithSets
import com.arise.app.domain.model.XpSummary
import com.arise.app.domain.productivity.DailyMissionsCalculator
import com.arise.app.domain.progress.DashboardProgressSummary
import com.arise.app.domain.progress.ProgressCalculators
import com.arise.app.service.timer.ReminderAlarmScheduler
import com.arise.app.ui.animation.AnimationController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgressRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val progressDao: ProgressDao,
    private val workoutRepository: WorkoutRepository,
    private val exerciseRepository: ExerciseRepository,
    private val productivityDao: ProductivityDao,
    private val reminderScheduler: ReminderAlarmScheduler,
    private val animationController: AnimationController,
    private val clock: MonotonicClock
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val dateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)

    private var cachedKey: CacheKey? = null
    private var cachedSummary: DashboardProgressSummary? = null

    fun observeNotificationPreferences(): Flow<NotificationPreferences> =
        progressDao.observeNotificationSettings().map { it?.toDomain() ?: NotificationPreferences() }

    suspend fun getNotificationPreferences(): NotificationPreferences =
        progressDao.getNotificationSettings()?.toDomain() ?: NotificationPreferences()

    suspend fun updateNotificationPreferences(prefs: NotificationPreferences) {
        progressDao.upsertNotificationSettings(prefs.toEntity())
        reminderScheduler.syncAll(prefs)
    }

    suspend fun syncScheduledReminders() {
        reminderScheduler.syncAll(getNotificationPreferences())
    }

    suspend fun setSleepRoutineDoneToday(done: Boolean) {
        val todayStr = todayLocalDate().toString()
        progressDao.upsertSleepLog(
            SleepLogEntity(
                localDate = todayStr,
                completed = done,
                updatedAtEpochMs = clock.wallTimeMs()
            )
        )
    }

    suspend fun saveTodayReflection(content: String) {
        val todayStr = todayLocalDate().toString()
        progressDao.upsertReflection(
            DailyReflectionEntity(
                localDate = todayStr,
                content = content.trim(),
                updatedAtEpochMs = clock.wallTimeMs()
            )
        )
    }

    /**
     * Observes relevant tables and recalculates dashboard metrics only when underlying inputs change.
     */
    fun observeDashboardProgress(): Flow<DashboardProgressSummary> {
        val trainingFlow = combine(
            workoutRepository.observeCompletedSessions(),
            exerciseRepository.observePersonalRecords(),
            productivityDao.observeAllRestDays()
        ) { workouts, prs, restDayEntities ->
            Triple(workouts, prs, restDayEntities.map { RestDay(it.localDate, it.note, it.createdAtEpochMs) })
        }.distinctUntilChanged()

        val productivityFlow = combine(
            productivityDao.observeAllFocusSessions(),
            productivityDao.observeAllTasks(),
            progressDao.observeAllSleepLogs()
        ) { focusEntities, taskEntities, sleepEntities ->
            val focus = focusEntities.map {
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
            val tasks = taskEntities.map {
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
            Triple(focus, tasks, sleepEntities)
        }.distinctUntilChanged()

        val reflectionFlow = progressDao.observeReflection(todayLocalDate().toString())
            .map { it?.content.orEmpty() }
            .distinctUntilChanged()

        return combine(trainingFlow, productivityFlow, reflectionFlow) { training, prod, reflection ->
            val zone = ZoneId.systemDefault()
            val nowZoned = Instant.ofEpochMilli(clock.wallTimeMs()).atZone(zone)
            val today = nowZoned.toLocalDate()
            val hour = nowZoned.hour

            val key = CacheKey(
                todayStr = today.toString(),
                hourBucket = hour,
                workouts = training.first,
                prs = training.second,
                restDays = training.third,
                focus = prod.first,
                tasks = prod.second,
                sleepLogs = prod.third,
                reflection = reflection
            )

            val existingSummary = cachedSummary
            if (cachedKey == key && existingSummary != null) {
                return@combine existingSummary
            }

            val summary = computeDashboardSummary(
                today = today,
                hour = hour,
                zone = zone,
                workouts = training.first,
                prs = training.second,
                restDays = training.third,
                focusSessions = prod.first,
                tasks = prod.second,
                sleepLogs = prod.third,
                reflection = reflection
            )
            cachedKey = key
            cachedSummary = summary
            val prCount = training.second.values.sumOf { pr ->
                (if (pr.bestSingleSetReps > 0) 1 else 0) +
                    (if (pr.bestTotalReps > 0) 1 else 0) +
                    (if (pr.longestDurationSeconds > 0) 1 else 0)
            }
            detectAndTriggerProgressionAnimations(summary, today.toString(), prCount)
            summary
        }
    }

    fun resetXpBaseline() {
        cachedKey = null
        cachedSummary = null
        prefs.edit()
            .remove(KEY_LAST_KNOWN_XP)
            .remove(KEY_LAST_KNOWN_LEVEL)
            .remove(KEY_LAST_PR_COUNT)
            .remove(KEY_LAST_STREAK_DAYS)
            .remove(KEY_LAST_MISSIONS_DATE)
            .remove(KEY_LAST_MISSIONS_MASK)
            .remove(KEY_LAST_CELEBRATED_SCORE_DATE)
            .apply()
    }

    @Synchronized
    private fun detectAndTriggerProgressionAnimations(
        summary: DashboardProgressSummary,
        todayStr: String,
        prCount: Int
    ) {
        val currentXp = summary.xp.totalXp
        val currentLevel = summary.xp.milestone.level
        val prevXp = prefs.getInt(KEY_LAST_KNOWN_XP, -1)
        val prevLevel = prefs.getInt(KEY_LAST_KNOWN_LEVEL, -1)
        val prevPrCount = prefs.getInt(KEY_LAST_PR_COUNT, -1)
        val prevStreak = prefs.getInt(KEY_LAST_STREAK_DAYS, -1)
        val currentMissionMask =
            (if (summary.missions.workoutOrRestDone) 1 else 0) or
                (if (summary.missions.focusSessionDone) 2 else 0) or
                (if (summary.missions.threePrioritiesDone) 4 else 0)

        if (prevXp < 0 || prevLevel < 0) {
            prefs.edit()
                .putInt(KEY_LAST_KNOWN_XP, currentXp)
                .putInt(KEY_LAST_KNOWN_LEVEL, currentLevel)
                .putInt(KEY_LAST_PR_COUNT, prCount)
                .putInt(KEY_LAST_STREAK_DAYS, summary.streakDays)
                .putString(KEY_LAST_MISSIONS_DATE, todayStr)
                .putInt(KEY_LAST_MISSIONS_MASK, currentMissionMask)
                .apply()
            return
        }

        // XP & Level-Up / Rank Emblem progression
        if (currentLevel > prevLevel) {
            prefs.edit()
                .putInt(KEY_LAST_KNOWN_XP, currentXp)
                .putInt(KEY_LAST_KNOWN_LEVEL, currentLevel)
                .apply()
            animationController.triggerLevelUp(
                newLevel = currentLevel,
                rankTitle = summary.xp.milestone.title
            )
            animationController.triggerRankEmblem(summary.xp.milestone.title)
        } else if (currentXp > prevXp) {
            val prevFraction = XpSummary(
                totalXp = prevXp,
                milestone = LevelMilestone.fromXp(prevXp)
            ).progressFraction
            prefs.edit()
                .putInt(KEY_LAST_KNOWN_XP, currentXp)
                .putInt(KEY_LAST_KNOWN_LEVEL, currentLevel)
                .apply()
            animationController.triggerXpEarned(
                amount = currentXp - prevXp,
                progressBefore = prevFraction,
                progressAfter = summary.xp.progressFraction
            )
        } else if (currentXp < prevXp || currentLevel != prevLevel) {
            prefs.edit()
                .putInt(KEY_LAST_KNOWN_XP, currentXp)
                .putInt(KEY_LAST_KNOWN_LEVEL, currentLevel)
                .apply()
        }

        // Personal Record achievements
        if (prevPrCount >= 0 && prCount > prevPrCount) {
            val newPrs = prCount - prevPrCount
            animationController.triggerAchievementBadge(
                badgeTitle = if (newPrs == 1) "New Personal Record" else "$newPrs New Personal Records",
                subtitle = "PR milestone achieved"
            )
        }
        prefs.edit().putInt(KEY_LAST_PR_COUNT, prCount).apply()

        // Streak flame ignition when streak advances
        if (prevStreak >= 0 && summary.streakDays > prevStreak) {
            animationController.triggerStreakFlame(summary.streakDays)
        }
        prefs.edit().putInt(KEY_LAST_STREAK_DAYS, summary.streakDays).apply()

        // Daily missions flip when newly completed today
        val prevMissionDate = prefs.getString(KEY_LAST_MISSIONS_DATE, null)
        val prevMask = if (prevMissionDate == todayStr) prefs.getInt(KEY_LAST_MISSIONS_MASK, 0) else 0
        val newlyCompletedMask = currentMissionMask and prevMask.inv()
        if (newlyCompletedMask and 1 != 0) {
            animationController.triggerMissionFlip(
                if (summary.missions.isRestDayToday) "Scheduled Rest Day" else "Finish Today's Workout"
            )
        }
        if (newlyCompletedMask and 2 != 0) {
            animationController.triggerMissionFlip("Complete 1 Focus Session")
        }
        if (newlyCompletedMask and 4 != 0) {
            animationController.triggerMissionFlip("Finish 3 Daily Priorities")
        }
        prefs.edit()
            .putString(KEY_LAST_MISSIONS_DATE, todayStr)
            .putInt(KEY_LAST_MISSIONS_MASK, currentMissionMask)
            .apply()

        if (summary.todayScore.totalScore >= 100) {
            val celebratedDate = prefs.getString(KEY_LAST_CELEBRATED_SCORE_DATE, null)
            if (celebratedDate != todayStr) {
                prefs.edit().putString(KEY_LAST_CELEBRATED_SCORE_DATE, todayStr).apply()
                animationController.triggerDailyGoal("Daily Score 100 / 100")
            }
        }
    }

    private fun computeDashboardSummary(
        today: LocalDate,
        hour: Int,
        zone: ZoneId,
        workouts: List<WorkoutSessionWithSets>,
        prs: Map<Long, PersonalRecord>,
        restDays: List<RestDay>,
        focusSessions: List<FocusSession>,
        tasks: List<FocusTask>,
        sleepLogs: List<SleepLogEntity>,
        reflection: String
    ): DashboardProgressSummary {
        val todayStr = today.toString()
        val sleepDoneDates = sleepLogs
            .filter { it.completed }
            .mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }
            .toSet()

        val xp = ProgressCalculators.calculateXp(
            completedWorkouts = workouts,
            focusSessions = focusSessions,
            tasks = tasks,
            restDays = restDays,
            personalRecords = prs.values,
            today = today,
            zoneId = zone
        )
        val streak = ProgressCalculators.calculateStreakDays(
            today = today,
            completedWorkouts = workouts,
            restDays = restDays,
            zoneId = zone
        )
        val (todayScore, weeklyAvg, monthlyAvg) = ProgressCalculators.calculateDailyScoreAndAverages(
            today = today,
            completedWorkouts = workouts,
            restDays = restDays,
            focusSessions = focusSessions,
            tasks = tasks,
            sleepDoneDates = sleepDoneDates,
            zoneId = zone
        )

        val todayWorkoutDuration = workouts
            .filter { Instant.ofEpochMilli(it.session.startedAtEpochMs).atZone(zone).toLocalDate() == today }
            .sumOf { it.session.activeDurationSeconds }

        val todayFocusSeconds = focusSessions
            .filter { it.status == FocusSessionStatus.COMPLETED && it.localDate == todayStr }
            .sumOf { it.actualDurationSeconds }

        val isRestToday = restDays.any { it.localDate == todayStr }
        val missions = DailyMissionsCalculator.calculate(
            today = today,
            completedWorkouts = workouts,
            isRestDayToday = isRestToday,
            focusSessions = focusSessions,
            tasks = tasks,
            zoneId = zone
        )
        val todayPriorities = tasks.filter { it.priorityForDate == todayStr }

        return DashboardProgressSummary(
            greeting = ProgressCalculators.greetingForHour(hour),
            formattedDate = today.format(dateFormatter),
            xp = xp,
            streakDays = streak,
            todayScore = todayScore,
            weeklyAverageScore = weeklyAvg,
            monthlyAverageScore = monthlyAvg,
            todayWorkoutDurationSeconds = todayWorkoutDuration,
            todayFocusSeconds = todayFocusSeconds,
            missions = missions,
            todayPriorities = todayPriorities,
            sleepRoutineDoneToday = today in sleepDoneDates,
            todayReflection = reflection
        )
    }

    private fun todayLocalDate(): LocalDate =
        Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

    private data class CacheKey(
        val todayStr: String,
        val hourBucket: Int,
        val workouts: List<WorkoutSessionWithSets>,
        val prs: Map<Long, PersonalRecord>,
        val restDays: List<RestDay>,
        val focus: List<FocusSession>,
        val tasks: List<FocusTask>,
        val sleepLogs: List<SleepLogEntity>,
        val reflection: String
    )

    private companion object {
        const val PREFS_NAME = "arise_progress_prefs"
        const val KEY_LAST_KNOWN_XP = "last_known_xp"
        const val KEY_LAST_KNOWN_LEVEL = "last_known_level"
        const val KEY_LAST_PR_COUNT = "last_known_pr_count"
        const val KEY_LAST_STREAK_DAYS = "last_known_streak_days"
        const val KEY_LAST_MISSIONS_DATE = "last_missions_date"
        const val KEY_LAST_MISSIONS_MASK = "last_missions_mask"
        const val KEY_LAST_CELEBRATED_SCORE_DATE = "last_celebrated_score_date"
    }
}

private fun NotificationSettingsEntity.toDomain() = NotificationPreferences(
    workoutReminderEnabled = workoutReminderEnabled,
    workoutHour = workoutHour,
    workoutMinute = workoutMinute,
    restTimerEndEnabled = restTimerEndEnabled,
    focusCompleteEnabled = focusCompleteEnabled,
    studyReminderEnabled = studyReminderEnabled,
    studyHour = studyHour,
    studyMinute = studyMinute,
    allowanceWarningsEnabled = allowanceWarningsEnabled,
    pendingPriorityDeadlineEnabled = pendingPriorityDeadlineEnabled,
    priorityHour = priorityHour,
    priorityMinute = priorityMinute,
    bedtimeReminderEnabled = bedtimeReminderEnabled,
    bedtimeHour = bedtimeHour,
    bedtimeMinute = bedtimeMinute,
    wakeUpReminderEnabled = wakeUpReminderEnabled,
    wakeHour = wakeHour,
    wakeMinute = wakeMinute,
    dailyReflectionEnabled = dailyReflectionEnabled,
    reflectionHour = reflectionHour,
    reflectionMinute = reflectionMinute
)

private fun NotificationPreferences.toEntity() = NotificationSettingsEntity(
    id = NotificationSettingsEntity.SINGLETON_ID,
    workoutReminderEnabled = workoutReminderEnabled,
    workoutHour = workoutHour,
    workoutMinute = workoutMinute,
    restTimerEndEnabled = restTimerEndEnabled,
    focusCompleteEnabled = focusCompleteEnabled,
    studyReminderEnabled = studyReminderEnabled,
    studyHour = studyHour,
    studyMinute = studyMinute,
    allowanceWarningsEnabled = allowanceWarningsEnabled,
    pendingPriorityDeadlineEnabled = pendingPriorityDeadlineEnabled,
    priorityHour = priorityHour,
    priorityMinute = priorityMinute,
    bedtimeReminderEnabled = bedtimeReminderEnabled,
    bedtimeHour = bedtimeHour,
    bedtimeMinute = bedtimeMinute,
    wakeUpReminderEnabled = wakeUpReminderEnabled,
    wakeHour = wakeHour,
    wakeMinute = wakeMinute,
    dailyReflectionEnabled = dailyReflectionEnabled,
    reflectionHour = reflectionHour,
    reflectionMinute = reflectionMinute
)
