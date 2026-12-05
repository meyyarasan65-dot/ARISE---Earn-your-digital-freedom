package com.arise.app.service.timer

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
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
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.db.dao.ProgressDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class RestTimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED
}

data class RestTimerState(
    val status: RestTimerStatus = RestTimerStatus.IDLE,
    val configuredSeconds: Int = DEFAULT_REST_SECONDS,
    val endElapsedRealtimeMs: Long? = null,
    val pausedRemainingMs: Long = DEFAULT_REST_SECONDS * 1000L,
    val nextExerciseName: String? = null,
    val defaultRestSeconds: Int = DEFAULT_REST_SECONDS,
    val autoStartAfterSet: Boolean = true
) {
    fun remainingSecondsAt(nowElapsedMs: Long): Int {
        val remainingMs = when (status) {
            RestTimerStatus.IDLE -> configuredSeconds * 1000L
            RestTimerStatus.RUNNING -> ((endElapsedRealtimeMs ?: nowElapsedMs) - nowElapsedMs).coerceAtLeast(0L)
            RestTimerStatus.PAUSED -> pausedRemainingMs.coerceAtLeast(0L)
            RestTimerStatus.COMPLETED -> 0L
        }
        return ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    companion object {
        const val DEFAULT_REST_SECONDS = 60
    }
}

@Singleton
class RestTimerController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val clock: MonotonicClock,
    private val permissionHelper: PermissionHelper,
    private val progressDao: ProgressDao
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<RestTimerState> = _state.asStateFlow()

    fun start(durationSeconds: Int, nextExerciseName: String?) {
        val safeSeconds = durationSeconds.coerceIn(MIN_REST_SECONDS, MAX_REST_SECONDS)
        val durationMs = safeSeconds * 1000L
        val endElapsed = clock.elapsedRealtimeMs() + durationMs
        val updated = _state.value.copy(
            status = RestTimerStatus.RUNNING,
            configuredSeconds = safeSeconds,
            endElapsedRealtimeMs = endElapsed,
            pausedRemainingMs = durationMs,
            nextExerciseName = nextExerciseName
        )
        persistAndEmit(updated)
        scheduleAlarm(endElapsed)
        cancelCompletionNotification()
    }

    fun pause() {
        val current = _state.value
        if (current.status != RestTimerStatus.RUNNING) return
        val remainingMs = ((current.endElapsedRealtimeMs ?: clock.elapsedRealtimeMs()) - clock.elapsedRealtimeMs())
            .coerceAtLeast(0L)
        cancelAlarm()
        val updated = current.copy(
            status = RestTimerStatus.PAUSED,
            endElapsedRealtimeMs = null,
            pausedRemainingMs = remainingMs
        )
        persistAndEmit(updated)
    }

    fun resume() {
        val current = _state.value
        if (current.status != RestTimerStatus.PAUSED) return
        val remainingMs = current.pausedRemainingMs.coerceAtLeast(1000L)
        val endElapsed = clock.elapsedRealtimeMs() + remainingMs
        val updated = current.copy(
            status = RestTimerStatus.RUNNING,
            endElapsedRealtimeMs = endElapsed
        )
        persistAndEmit(updated)
        scheduleAlarm(endElapsed)
    }

    fun reset(nextExerciseName: String? = _state.value.nextExerciseName) {
        cancelAlarm()
        cancelCompletionNotification()
        val current = _state.value
        val updated = current.copy(
            status = RestTimerStatus.IDLE,
            endElapsedRealtimeMs = null,
            pausedRemainingMs = current.configuredSeconds * 1000L,
            nextExerciseName = nextExerciseName
        )
        persistAndEmit(updated)
    }

    fun addSeconds(deltaSeconds: Int = 15) {
        val current = _state.value
        val deltaMs = deltaSeconds * 1000L
        when (current.status) {
            RestTimerStatus.RUNNING -> {
                val now = clock.elapsedRealtimeMs()
                val newEnd = (current.endElapsedRealtimeMs ?: now).coerceAtLeast(now) + deltaMs
                val updated = current.copy(
                    configuredSeconds = (current.configuredSeconds + deltaSeconds)
                        .coerceAtMost(MAX_REST_SECONDS),
                    endElapsedRealtimeMs = newEnd
                )
                persistAndEmit(updated)
                scheduleAlarm(newEnd)
            }
            RestTimerStatus.PAUSED -> {
                val newRemaining = (current.pausedRemainingMs + deltaMs)
                    .coerceAtMost(MAX_REST_SECONDS * 1000L)
                val updated = current.copy(
                    configuredSeconds = (current.configuredSeconds + deltaSeconds)
                        .coerceAtMost(MAX_REST_SECONDS),
                    pausedRemainingMs = newRemaining
                )
                persistAndEmit(updated)
            }
            RestTimerStatus.IDLE, RestTimerStatus.COMPLETED -> {
                val newConfigured = (current.configuredSeconds + deltaSeconds)
                    .coerceIn(MIN_REST_SECONDS, MAX_REST_SECONDS)
                val updated = current.copy(
                    status = RestTimerStatus.IDLE,
                    configuredSeconds = newConfigured,
                    pausedRemainingMs = newConfigured * 1000L
                )
                persistAndEmit(updated)
            }
        }
    }

    fun skip() {
        cancelAlarm()
        cancelCompletionNotification()
        val current = _state.value
        persistAndEmit(
            current.copy(
                status = RestTimerStatus.IDLE,
                endElapsedRealtimeMs = null,
                pausedRemainingMs = current.configuredSeconds * 1000L
            )
        )
    }

    fun dismissCompleted() {
        cancelCompletionNotification()
        val current = _state.value
        if (current.status == RestTimerStatus.COMPLETED) {
            persistAndEmit(
                current.copy(
                    status = RestTimerStatus.IDLE,
                    endElapsedRealtimeMs = null,
                    pausedRemainingMs = current.configuredSeconds * 1000L
                )
            )
        }
    }

    fun setDefaultRestSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(MIN_REST_SECONDS, MAX_REST_SECONDS)
        val current = _state.value
        val updated = if (current.status == RestTimerStatus.IDLE) {
            current.copy(
                defaultRestSeconds = clamped,
                configuredSeconds = clamped,
                pausedRemainingMs = clamped * 1000L
            )
        } else {
            current.copy(defaultRestSeconds = clamped)
        }
        persistAndEmit(updated)
    }

    fun setAutoStartAfterSet(enabled: Boolean) {
        persistAndEmit(_state.value.copy(autoStartAfterSet = enabled))
    }

    fun updateNextExerciseName(name: String?) {
        persistAndEmit(_state.value.copy(nextExerciseName = name))
    }

    /**
     * Called when the scheduled AlarmManager PendingIntent fires, or when UI reconciles
     * an already-elapsed running timer after returning to foreground.
     */
    fun onAlarmFired() {
        val current = _state.value
        if (current.status != RestTimerStatus.RUNNING) return
        val updated = current.copy(
            status = RestTimerStatus.COMPLETED,
            endElapsedRealtimeMs = null,
            pausedRemainingMs = 0L
        )
        persistAndEmit(updated)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val enabled = progressDao.getNotificationSettings()?.restTimerEndEnabled ?: true
            if (enabled) {
                playCompletionFeedback(current.nextExerciseName)
            }
        }
    }

    fun reconcileIfExpired() {
        val current = _state.value
        if (current.status == RestTimerStatus.RUNNING) {
            val end = current.endElapsedRealtimeMs ?: return
            if (clock.elapsedRealtimeMs() >= end) {
                onAlarmFired()
            }
        }
    }

    private fun scheduleAlarm(triggerAtElapsedMs: Long) {
        val pendingIntent = alarmPendingIntent()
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

    private fun cancelAlarm() {
        alarmManager.cancel(alarmPendingIntent())
    }

    private fun alarmPendingIntent(): PendingIntent {
        val intent = Intent(context, RestTimerAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_REST_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun playCompletionFeedback(nextExerciseName: String?) {
        playTone()
        vibrateOnce()
        postCompletionNotification(nextExerciseName)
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
            // Audio playback may be restricted in silent/DND modes.
        }
    }

    private fun vibrateOnce() {
        try {
            val pattern = longArrayOf(0L, 220L, 120L, 260L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator?.vibrate(
                    VibrationEffect.createWaveform(pattern, -1)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        } catch (_: Exception) {
            // Vibration hardware or permission unavailable.
        }
    }

    private fun postCompletionNotification(nextExerciseName: String?) {
        if (!permissionHelper.hasNotificationPermission()) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Rest Timer",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when a workout rest period finishes."
            enableVibration(true)
        }
        notificationManager.createNotificationChannel(channel)

        val openWorkoutIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NAVIGATE_TAB, MainActivity.TAB_TRAIN)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_TRAIN,
            openWorkoutIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = if (!nextExerciseName.isNullOrBlank()) {
            "Next up: $nextExerciseName"
        } else {
            "Ready for your next set."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setContentTitle("ARISE • Rest complete")
            .setContentText(bodyText)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun cancelCompletionNotification() {
        notificationManager.cancel(NOTIFICATION_ID)
    }

    private fun persistAndEmit(state: RestTimerState) {
        prefs.edit()
            .putString(KEY_STATUS, state.status.name)
            .putInt(KEY_CONFIGURED_SECONDS, state.configuredSeconds)
            .putLong(KEY_END_ELAPSED_MS, state.endElapsedRealtimeMs ?: -1L)
            .putLong(KEY_PAUSED_REMAINING_MS, state.pausedRemainingMs)
            .putString(KEY_NEXT_EXERCISE, state.nextExerciseName)
            .putInt(KEY_DEFAULT_REST_SECONDS, state.defaultRestSeconds)
            .putBoolean(KEY_AUTO_START, state.autoStartAfterSet)
            .apply()
        _state.value = state
    }

    private fun loadState(): RestTimerState {
        val statusName = prefs.getString(KEY_STATUS, RestTimerStatus.IDLE.name)
        val rawStatus = runCatching {
            RestTimerStatus.valueOf(statusName ?: RestTimerStatus.IDLE.name)
        }.getOrDefault(RestTimerStatus.IDLE)

        val defaultSeconds = prefs.getInt(KEY_DEFAULT_REST_SECONDS, RestTimerState.DEFAULT_REST_SECONDS)
            .coerceIn(MIN_REST_SECONDS, MAX_REST_SECONDS)
        val configured = prefs.getInt(KEY_CONFIGURED_SECONDS, defaultSeconds)
            .coerceIn(MIN_REST_SECONDS, MAX_REST_SECONDS)
        val rawEnd = prefs.getLong(KEY_END_ELAPSED_MS, -1L)
        val endElapsed = if (rawEnd > 0L) rawEnd else null
        val pausedRemaining = prefs.getLong(KEY_PAUSED_REMAINING_MS, configured * 1000L)
        val nextExercise = prefs.getString(KEY_NEXT_EXERCISE, null)
        val autoStart = prefs.getBoolean(KEY_AUTO_START, true)

        // After device reboot elapsedRealtime resets; avoid stale future end timestamps.
        val resolvedStatus = if (rawStatus == RestTimerStatus.RUNNING &&
            (endElapsed == null || endElapsed - clock.elapsedRealtimeMs() > MAX_REST_SECONDS * 1000L)
        ) {
            RestTimerStatus.IDLE
        } else {
            rawStatus
        }

        return RestTimerState(
            status = resolvedStatus,
            configuredSeconds = configured,
            endElapsedRealtimeMs = if (resolvedStatus == RestTimerStatus.RUNNING) endElapsed else null,
            pausedRemainingMs = pausedRemaining,
            nextExerciseName = nextExercise,
            defaultRestSeconds = defaultSeconds,
            autoStartAfterSet = autoStart
        )
    }

    companion object {
        const val MIN_REST_SECONDS = 5
        const val MAX_REST_SECONDS = 600
        private const val PREFS_NAME = "arise_rest_timer_prefs"
        private const val KEY_STATUS = "status"
        private const val KEY_CONFIGURED_SECONDS = "configured_seconds"
        private const val KEY_END_ELAPSED_MS = "end_elapsed_ms"
        private const val KEY_PAUSED_REMAINING_MS = "paused_remaining_ms"
        private const val KEY_NEXT_EXERCISE = "next_exercise"
        private const val KEY_DEFAULT_REST_SECONDS = "default_rest_seconds"
        private const val KEY_AUTO_START = "auto_start"
        private const val REQUEST_CODE_REST_ALARM = 4001
        private const val REQUEST_CODE_OPEN_TRAIN = 4002
        private const val CHANNEL_ID = "arise_rest_timer_channel"
        private const val NOTIFICATION_ID = 2001
    }
}
