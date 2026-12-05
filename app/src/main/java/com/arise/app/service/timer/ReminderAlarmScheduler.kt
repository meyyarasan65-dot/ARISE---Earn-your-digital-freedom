package com.arise.app.service.timer

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.arise.app.MainActivity
import com.arise.app.R
import com.arise.app.core.permissions.PermissionHelper
import com.arise.app.core.time.MonotonicClock
import com.arise.app.domain.model.NotificationPreferences
import com.arise.app.domain.model.ReminderKind
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderAlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val permissionHelper: PermissionHelper,
    private val clock: MonotonicClock
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun syncAll(prefs: NotificationPreferences) {
        syncSingle(ReminderKind.WORKOUT, prefs.workoutReminderEnabled, prefs.workoutHour, prefs.workoutMinute)
        syncSingle(ReminderKind.STUDY, prefs.studyReminderEnabled, prefs.studyHour, prefs.studyMinute)
        syncSingle(ReminderKind.PENDING_PRIORITY, prefs.pendingPriorityDeadlineEnabled, prefs.priorityHour, prefs.priorityMinute)
        syncSingle(ReminderKind.BEDTIME, prefs.bedtimeReminderEnabled, prefs.bedtimeHour, prefs.bedtimeMinute)
        syncSingle(ReminderKind.WAKE_UP, prefs.wakeUpReminderEnabled, prefs.wakeHour, prefs.wakeMinute)
        syncSingle(ReminderKind.DAILY_REFLECTION, prefs.dailyReflectionEnabled, prefs.reflectionHour, prefs.reflectionMinute)
    }

    fun cancelAll() {
        ReminderKind.entries.forEach { kind ->
            alarmManager.cancel(pendingIntentFor(kind))
        }
    }

    fun syncSingle(kind: ReminderKind, enabled: Boolean, hour: Int, minute: Int) {
        val pending = pendingIntentFor(kind)
        alarmManager.cancel(pending)
        if (!enabled) return

        val zone = ZoneId.systemDefault()
        val nowZoned = Instant.ofEpochMilli(clock.wallTimeMs()).atZone(zone)
        var target = nowZoned.toLocalDate()
            .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            .atZone(zone)
        if (!target.isAfter(nowZoned.plusSeconds(10))) {
            target = target.plusDays(1)
        }
        val triggerAtWallMs = target.toInstant().toEpochMilli()

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtWallMs,
                pending
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtWallMs,
                pending
            )
        }
    }

    fun postReminderNotification(kind: ReminderKind, customBody: String? = null) {
        if (!permissionHelper.hasNotificationPermission()) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Scheduled workout, study, priority, sleep, and reflection reminders."
        }
        notificationManager.createNotificationChannel(channel)

        val targetTab = when (kind) {
            ReminderKind.WORKOUT -> MainActivity.TAB_TRAIN
            ReminderKind.STUDY, ReminderKind.PENDING_PRIORITY -> MainActivity.TAB_FOCUS
            ReminderKind.BEDTIME, ReminderKind.WAKE_UP, ReminderKind.DAILY_REFLECTION -> MainActivity.TAB_HOME
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NAVIGATE_TAB, targetTab)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            kind.requestCode + 100,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setContentTitle("ARISE • ${kind.title}")
            .setContentText(customBody ?: kind.defaultBody)
            .setContentIntent(contentPending)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(kind.requestCode, notification)
    }

    private fun pendingIntentFor(kind: ReminderKind): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_KIND, kind.name)
        }
        return PendingIntent.getBroadcast(
            context,
            kind.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val EXTRA_REMINDER_KIND = "extra_reminder_kind"
        private const val CHANNEL_ID = "arise_reminders_channel"
    }
}
