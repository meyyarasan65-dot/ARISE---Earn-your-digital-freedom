package com.arise.app.service.enforcement

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.arise.app.MainActivity
import com.arise.app.R
import com.arise.app.core.permissions.PermissionHelper
import com.arise.app.core.time.MonotonicClock
import com.arise.app.data.apps.InstalledAppsRepository
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.data.enforcement.EnforcementRepository
import com.arise.app.data.wallet.WalletRepository
import com.arise.app.domain.blocker.AllowanceAlertEvaluator
import com.arise.app.domain.blocker.BlockingPolicy
import com.arise.app.domain.blocker.EnforcementEvaluationInput
import com.arise.app.domain.blocker.EssentialWhitelist
import com.arise.app.domain.blocker.ForegroundAppDetector
import com.arise.app.domain.blocker.UsageSessionBuffer
import com.arise.app.domain.model.BlockerConfig
import com.arise.app.domain.model.RestrictedApp
import com.arise.app.service.overlay.BlockOverlayManager
import com.arise.app.service.overlay.OverlayBlockPayload
import com.arise.app.service.receiver.ScreenStateReceiver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

@AndroidEntryPoint
class BlockerForegroundService : Service() {

    @Inject lateinit var preferencesRepository: BlockerPreferencesRepository
    @Inject lateinit var installedAppsRepository: InstalledAppsRepository
    @Inject lateinit var foregroundAppDetector: ForegroundAppDetector
    @Inject lateinit var blockingPolicy: BlockingPolicy
    @Inject lateinit var blockOverlayManager: BlockOverlayManager
    @Inject lateinit var permissionHelper: PermissionHelper
    @Inject lateinit var walletRepository: WalletRepository
    @Inject lateinit var enforcementRepository: EnforcementRepository
    @Inject lateinit var clock: MonotonicClock

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pollingJob: Job? = null
    private var stateObserverJob: Job? = null

    private var screenStateReceiver: ScreenStateReceiver? = null
    private var dynamicEssentialPackages: Set<String> = emptySet()
    @Volatile private var restrictedAppsByPackage: Map<String, RestrictedApp> = emptyMap()
    @Volatile private var studyWhitelistPackages: Set<String> = emptySet()

    private val usageBuffer = UsageSessionBuffer()
    private val evaluateMutex = Mutex()

    private lateinit var powerManager: PowerManager
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        dynamicEssentialPackages = installedAppsRepository.resolveDynamicEssentialPackages()

        createNotificationChannels()
        startAsForeground()
        registerScreenReceiver()

        val interactive = powerManager.isInteractive
        preferencesRepository.updateServiceHealth {
            it.copy(
                isRunning = true,
                isScreenOn = interactive,
                startFailureReason = null
            )
        }

        stateObserverJob = serviceScope.launch {
            enforcementRepository.importLegacyPhase0RestrictedAppsIfNeeded()
            combine(
                preferencesRepository.config,
                enforcementRepository.observeRestrictedApps(),
                enforcementRepository.observeStudyWhitelist()
            ) { config, restrictedList, studyList ->
                Triple(config, restrictedList, studyList)
            }.collect { (config, restrictedList, studyList) ->
                restrictedAppsByPackage = restrictedList.associateBy { it.packageName }
                studyWhitelistPackages = studyList.map { it.packageName }.toSet()
                applyConfigState(config, triggerImmediateReconcile = true)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val config = preferencesRepository.config.value
        if (!config.isEnabled || !permissionHelper.snapshot().coreBlockingReady) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_RECONCILE_NOW) {
            dynamicEssentialPackages = installedAppsRepository.resolveDynamicEssentialPackages()
            applyConfigState(config, triggerImmediateReconcile = true)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        stateObserverJob?.cancel()
        unregisterScreenReceiver()
        blockOverlayManager.hide()
        foregroundAppDetector.reset()
        val finalBatch = usageBuffer.onPauseOrScreenOff(clock.elapsedRealtimeMs(), clock.wallTimeMs())
        if (!finalBatch.isEmpty) {
            serviceScope.launch {
                withContext(NonCancellable) {
                    enforcementRepository.flushUsageAndSpendBatch(finalBatch)
                }
                serviceScope.cancel()
            }
        } else {
            serviceScope.cancel()
        }
        preferencesRepository.updateServiceHealth {
            it.copy(
                isRunning = false,
                isPollingActive = false
            )
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun applyConfigState(
        config: BlockerConfig,
        triggerImmediateReconcile: Boolean
    ) {
        if (!config.isEnabled) {
            stopSelfCleanly()
            return
        }

        val screenOn = powerManager.isInteractive
        val restrictedCount = restrictedAppsByPackage.size
        val shouldPoll = screenOn &&
            restrictedCount > 0 &&
            permissionHelper.hasUsageAccess() &&
            permissionHelper.hasOverlayPermission()

        if (!shouldPoll) {
            pausePolling(screenOn = screenOn)
            updateNotification(isPausedScreenOff = !screenOn, restrictedCount = restrictedCount)
            return
        }

        startOrRestartPolling(
            intervalSeconds = config.pollingIntervalSeconds,
            reconcileImmediately = triggerImmediateReconcile
        )
        updateNotification(isPausedScreenOff = false, restrictedCount = restrictedCount)
    }

    private fun startOrRestartPolling(
        intervalSeconds: Int,
        reconcileImmediately: Boolean
    ) {
        pollingJob?.cancel()
        preferencesRepository.updateServiceHealth {
            it.copy(isScreenOn = true, isPollingActive = true)
        }

        val intervalMs = intervalSeconds * 1000L
        pollingJob = serviceScope.launch {
            if (reconcileImmediately) {
                evaluateForeground(isReconcile = true)
            }
            while (isActive) {
                delay(intervalMs)
                if (!powerManager.isInteractive) {
                    pausePolling(screenOn = false)
                    break
                }
                evaluateForeground(isReconcile = false)
            }
        }
    }

    private fun pausePolling(screenOn: Boolean) {
        pollingJob?.cancel()
        pollingJob = null
        blockOverlayManager.hide()
        val batch = usageBuffer.onPauseOrScreenOff(clock.elapsedRealtimeMs(), clock.wallTimeMs())
        if (!batch.isEmpty) {
            serviceScope.launch {
                enforcementRepository.flushUsageAndSpendBatch(batch)
            }
        }
        preferencesRepository.updateServiceHealth {
            it.copy(
                isScreenOn = screenOn,
                isPollingActive = false
            )
        }
    }

    private suspend fun evaluateForeground(isReconcile: Boolean) = evaluateMutex.withLock {
        if (!powerManager.isInteractive || keyguardManager.isKeyguardLocked) {
            blockOverlayManager.hide()
            return@withLock
        }

        val config = preferencesRepository.config.value
        val restrictedMap = restrictedAppsByPackage
        if (!config.isEnabled || restrictedMap.isEmpty()) {
            blockOverlayManager.hide()
            return@withLock
        }

        val detection = foregroundAppDetector.detectForegroundApp(isReconcile = isReconcile)
        val pkg = detection.packageName
        val nowElapsed = clock.elapsedRealtimeMs()
        val nowWall = clock.wallTimeMs()

        val label = if (!pkg.isNullOrBlank()) installedAppsRepository.getAppLabel(pkg) else ""
        val restrictedApp = if (!pkg.isNullOrBlank()) restrictedMap[pkg] else null
        val isEssentialOrStudy = pkg.isNullOrBlank() ||
            EssentialWhitelist.isEssential(pkg, dynamicEssentialPackages + studyWhitelistPackages)

        val settings = walletRepository.getSettings()
        val dbBalance = walletRepository.getBalanceSeconds()
        val dbSpentToday = enforcementRepository.getSpentTodaySeconds()
        val dbAppUsageToday = if (!pkg.isNullOrBlank()) {
            enforcementRepository.getAppUsageTodaySeconds(pkg)
        } else {
            0
        }
        val activeOverrideExpiry = if (restrictedApp != null && !isEssentialOrStudy) {
            enforcementRepository.getActiveOverrideExpiryElapsed(restrictedApp.packageName)
        } else {
            null
        }

        // First update buffer if not currently blocked, or evaluate before accumulating?
        // Accumulate elapsed foreground time from the previous poll on the currently open app first
        // so that if credits hit zero on this tick, we flush the exact spent seconds and block now.
        val isBillableCandidate = restrictedApp != null &&
            !isEssentialOrStudy &&
            (activeOverrideExpiry == null || nowElapsed >= activeOverrideExpiry)

        val shouldPeriodicFlush = usageBuffer.onForegroundPoll(
            packageName = pkg,
            appLabel = label,
            isBillableRestricted = isBillableCandidate,
            nowElapsedMs = nowElapsed,
            nowWallMs = nowWall
        )

        val unbilledTotal = usageBuffer.unbilledSpendTotalSeconds()
        val unbilledApp = if (!pkg.isNullOrBlank()) usageBuffer.unbilledUsageForAppSeconds(pkg) else 0
        val effectiveBalance = dbBalance - unbilledTotal
        val effectiveSpentToday = dbSpentToday + unbilledTotal
        val effectiveAppSpentToday = dbAppUsageToday + unbilledApp

        val decision = blockingPolicy.evaluate(
            EnforcementEvaluationInput(
                isEnforcementEnabled = config.isEnabled,
                foregroundPackage = pkg,
                restrictedApp = restrictedApp,
                isEssentialOrStudyWhitelisted = isEssentialOrStudy,
                effectiveBalanceSeconds = effectiveBalance,
                effectiveSpentTodaySeconds = effectiveSpentToday,
                effectiveAppSpentTodaySeconds = effectiveAppSpentToday,
                settings = settings,
                activeOverrideExpiresAtElapsedMs = activeOverrideExpiry,
                nowElapsedMs = nowElapsed
            )
        )

        if (decision.shouldBlock && decision.targetPackage != null) {
            val flushBatch = usageBuffer.onPauseOrScreenOff(nowElapsed, nowWall)
            if (!flushBatch.isEmpty) {
                enforcementRepository.flushUsageAndSpendBatch(flushBatch)
            }

            val updatedBalance = walletRepository.getBalanceSeconds()
            val updatedSpent = enforcementRepository.getSpentTodaySeconds()
            val (usedOverrides, overrideLimit) = enforcementRepository.getTodayOverrideQuota()

            blockOverlayManager.show(
                OverlayBlockPayload(
                    blockedPackage = decision.targetPackage,
                    blockedAppLabel = label.ifBlank { decision.targetPackage },
                    balanceSeconds = updatedBalance,
                    blockReason = decision.reason,
                    overridesUsedToday = usedOverrides,
                    dailyOverrideLimit = overrideLimit
                )
            )
            checkAndSendAllowanceAlerts(
                spentTodaySeconds = updatedSpent,
                balanceSeconds = updatedBalance,
                justBlockedRestrictedApp = true
            )
        } else {
            blockOverlayManager.hide()
            if (shouldPeriodicFlush) {
                val batch = usageBuffer.drainPending(nowElapsed)
                enforcementRepository.flushUsageAndSpendBatch(batch)
            }
            checkAndSendAllowanceAlerts(
                spentTodaySeconds = effectiveSpentToday,
                balanceSeconds = effectiveBalance,
                justBlockedRestrictedApp = false
            )
        }

        preferencesRepository.updateServiceHealth {
            it.copy(
                isScreenOn = powerManager.isInteractive,
                lastPollElapsedMs = detection.detectedAtElapsedMs,
                lastForegroundPackage = pkg,
                lastBlockedPackage = if (decision.shouldBlock) decision.targetPackage else null
            )
        }
    }

    private suspend fun checkAndSendAllowanceAlerts(
        spentTodaySeconds: Int,
        balanceSeconds: Int,
        justBlockedRestrictedApp: Boolean
    ) {
        val todayStr = Instant.ofEpochMilli(clock.wallTimeMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
        val settings = walletRepository.getSettings()
        val decision = AllowanceAlertEvaluator.evaluate(
            spentTodaySeconds = spentTodaySeconds,
            balanceSeconds = balanceSeconds,
            settings = settings,
            todayStr = todayStr,
            justBlockedRestrictedApp = justBlockedRestrictedApp
        )
        if (decision.sendNinetyPercentAlert) {
            enforcementRepository.markNinetyPercentAlertSent(todayStr)
            postAlertNotification(
                notificationId = ALERT_NOTIFICATION_90_ID,
                title = "90% of daily allowance used",
                message = "Only 10% of today's entertainment allowance remains."
            )
        }
        if (decision.sendExhaustedAlert) {
            enforcementRepository.markExhaustedAlertSent(todayStr)
            postAlertNotification(
                notificationId = ALERT_NOTIFICATION_EXHAUSTED_ID,
                title = "Credits exhausted",
                message = "Finish a workout or focus session in ARISE to unlock restricted apps."
            )
        }
    }

    private fun registerScreenReceiver() {
        val receiver = ScreenStateReceiver(
            onScreenOff = {
                pausePolling(screenOn = false)
                updateNotification(
                    isPausedScreenOff = true,
                    restrictedCount = restrictedAppsByPackage.size
                )
            },
            onScreenOnOrUnlocked = {
                val config = preferencesRepository.config.value
                applyConfigState(config, triggerImmediateReconcile = true)
            }
        )
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenStateReceiver = receiver
    }

    private fun unregisterScreenReceiver() {
        screenStateReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
                // Already unregistered.
            }
        }
        screenStateReceiver = null
    }

    private fun startAsForeground() {
        val notification = buildNotification(
            isPausedScreenOff = !powerManager.isInteractive,
            restrictedCount = restrictedAppsByPackage.size
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannels() {
        val serviceChannel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.blocker_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.blocker_channel_description)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        notificationManager.createNotificationChannel(serviceChannel)

        val alertChannel = NotificationChannel(
            ALERTS_CHANNEL_ID,
            "Allowance Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts at 90% of daily allowance and when credits are exhausted."
        }
        notificationManager.createNotificationChannel(alertChannel)
    }

    private fun postAlertNotification(
        notificationId: Int,
        title: String,
        message: String
    ) {
        if (!permissionHelper.hasNotificationPermission()) return
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NAVIGATE_TAB, MainActivity.TAB_WALLET)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, ALERTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setContentTitle("ARISE • $title")
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(notificationId, notification)
    }

    private fun updateNotification(isPausedScreenOff: Boolean, restrictedCount: Int) {
        if (!permissionHelper.hasNotificationPermission()) return
        notificationManager.notify(
            NOTIFICATION_ID,
            buildNotification(isPausedScreenOff, restrictedCount)
        )
    }

    private fun buildNotification(isPausedScreenOff: Boolean, restrictedCount: Int): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = when {
            restrictedCount == 0 -> "Idle — no restricted apps selected"
            isPausedScreenOff -> "Paused while screen is off • $restrictedCount app(s)"
            else -> "Monitoring $restrictedCount restricted app(s)"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setContentTitle("ARISE")
            .setContentText(contentText)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun stopSelfCleanly() {
        pollingJob?.cancel()
        pollingJob = null
        blockOverlayManager.hide()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val ACTION_RECONCILE_NOW = "com.arise.app.action.RECONCILE_NOW"
        private const val CHANNEL_ID = "arise_enforcement_channel"
        private const val ALERTS_CHANNEL_ID = "arise_alerts_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ALERT_NOTIFICATION_90_ID = 1002
        private const val ALERT_NOTIFICATION_EXHAUSTED_ID = 1003
    }
}
