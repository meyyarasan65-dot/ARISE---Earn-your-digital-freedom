package com.arise.app.service.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.db.dao.ProductivityDao
import com.arise.app.data.db.dao.ProgressDao
import com.arise.app.domain.model.ReminderKind
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var progressDao: ProgressDao
    @Inject lateinit var productivityDao: ProductivityDao
    @Inject lateinit var reminderScheduler: ReminderAlarmScheduler
    @Inject lateinit var clock: MonotonicClock

    override fun onReceive(context: Context?, intent: Intent?) {
        val kindName = intent?.getStringExtra(ReminderAlarmScheduler.EXTRA_REMINDER_KIND) ?: return
        val kind = runCatching { ReminderKind.valueOf(kindName) }.getOrNull() ?: return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = progressDao.getNotificationSettings()
                val (enabled, hour, minute) = when (kind) {
                    ReminderKind.WORKOUT -> Triple(settings?.workoutReminderEnabled == true, settings?.workoutHour ?: 8, settings?.workoutMinute ?: 0)
                    ReminderKind.STUDY -> Triple(settings?.studyReminderEnabled == true, settings?.studyHour ?: 18, settings?.studyMinute ?: 0)
                    ReminderKind.PENDING_PRIORITY -> Triple(settings?.pendingPriorityDeadlineEnabled == true, settings?.priorityHour ?: 19, settings?.priorityMinute ?: 0)
                    ReminderKind.BEDTIME -> Triple(settings?.bedtimeReminderEnabled == true, settings?.bedtimeHour ?: 22, settings?.bedtimeMinute ?: 30)
                    ReminderKind.WAKE_UP -> Triple(settings?.wakeUpReminderEnabled == true, settings?.wakeHour ?: 6, settings?.wakeMinute ?: 30)
                    ReminderKind.DAILY_REFLECTION -> Triple(settings?.dailyReflectionEnabled == true, settings?.reflectionHour ?: 21, settings?.reflectionMinute ?: 0)
                }

                if (!enabled) return@launch

                if (kind == ReminderKind.PENDING_PRIORITY) {
                    val today = Instant.ofEpochMilli(clock.wallTimeMs())
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                    val todayStr = today.toString()
                    val tomorrowStr = today.plusDays(1).toString()
                    val tasks = productivityDao.observeAllTasks().first()
                    val pendingCount = tasks.count {
                        !it.isCompleted && (
                            it.priorityForDate == todayStr ||
                                (!it.deadlineDate.isNullOrBlank() && it.deadlineDate <= tomorrowStr)
                            )
                    }
                    if (pendingCount > 0) {
                        reminderScheduler.postReminderNotification(
                            kind = kind,
                            customBody = "$pendingCount pending priority/deadline item(s) waiting for today."
                        )
                    }
                } else {
                    reminderScheduler.postReminderNotification(kind)
                }

                reminderScheduler.syncSingle(kind, true, hour, minute)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
