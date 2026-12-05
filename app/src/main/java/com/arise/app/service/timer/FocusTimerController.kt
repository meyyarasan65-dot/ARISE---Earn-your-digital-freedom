package com.arise.app.service.timer

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.arise.app.MainActivity
import com.arise.app.R
import com.arise.app.core.permissions.PermissionHelper
import com.arise.app.domain.productivity.FocusRewardResult
import com.arise.app.domain.wallet.CreditFormatters
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusTimerController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val permissionHelper: PermissionHelper
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun scheduleCompletionAlarm(sessionId: Long, triggerAtElapsedMs: Long) {
        val pendingIntent = alarmPendingIntent(sessionId)
        alarmManager.cancel(pendingIntent)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsedMs,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsedMs,
                pendingIntent
            )
        }
    }

    fun cancelCompletionAlarm(sessionId: Long) {
        alarmManager.cancel(alarmPendingIntent(sessionId))
    }

    fun notifyFocusCompleted(reward: FocusRewardResult) {
        playTone()
        vibrateOnce()
        postCompletionNotification(reward)
    }

    private fun alarmPendingIntent(sessionId: Long): PendingIntent {
        val intent = Intent(context, FocusTimerAlarmReceiver::class.java).apply {
            putExtra(EXTRA_SESSION_ID, sessionId)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_FOCUS_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun playTone() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: return
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            ringtone.play()
        } catch (_: Exception) {
            // Audio may be muted or blocked.
        }
    }

    private fun vibrateOnce() {
        try {
            val pattern = longArrayOf(0L, 260L, 140L, 260L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        } catch (_: Exception) {
            // Vibration unavailable.
        }
    }

    private fun postCompletionNotification(reward: FocusRewardResult) {
        if (!permissionHelper.hasNotificationPermission()) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Focus Sessions",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifies when a focus or study session finishes."
            enableVibration(true)
        }
        notificationManager.createNotificationChannel(channel)

        val openFocusIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NAVIGATE_TAB, MainActivity.TAB_FOCUS)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_FOCUS,
            openFocusIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val creditedLabel = CreditFormatters.formatSignedDelta(reward.creditedSeconds)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setContentTitle("ARISE • Focus complete")
            .setContentText("${reward.subjectLabel} (${reward.durationMinutes}m) • $creditedLabel")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val EXTRA_SESSION_ID = "extra_focus_session_id"
        private const val REQUEST_CODE_FOCUS_ALARM = 5001
        private const val REQUEST_CODE_OPEN_FOCUS = 5002
        private const val CHANNEL_ID = "arise_focus_channel"
        private const val NOTIFICATION_ID = 3001
    }
}
