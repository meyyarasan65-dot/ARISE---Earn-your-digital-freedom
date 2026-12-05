package com.arise.app.service.enforcement

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.arise.app.core.permissions.PermissionHelper
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.data.productivity.ProductivityRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlockerServiceController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferencesRepository: BlockerPreferencesRepository,
    private val productivityRepository: ProductivityRepository,
    private val permissionHelper: PermissionHelper
) {
    fun ensureStartedIfNeeded(): Boolean {
        val config = preferencesRepository.config.value
        val permissions = permissionHelper.snapshot()
        val studyActive = runBlocking {
            val running = productivityRepository.getRunningFocusSession()
            running != null && running.isStudyMode && running.studyBlockedPackages.isNotEmpty()
        }
        if ((!config.isEnabled && !studyActive) || !permissions.coreBlockingReady) {
            return false
        }
        return startService()
    }

    fun ensureStartedForStudyMode(): Boolean {
        if (!permissionHelper.snapshot().coreBlockingReady) return false
        return startService()
    }

    fun startService(): Boolean {
        val intent = Intent(context, BlockerForegroundService::class.java)
        return try {
            ContextCompat.startForegroundService(context, intent)
            preferencesRepository.updateServiceHealth { it.copy(startFailureReason = null) }
            true
        } catch (e: Exception) {
            preferencesRepository.updateServiceHealth {
                it.copy(
                    isRunning = false,
                    isPollingActive = false,
                    startFailureReason = e.message ?: e::class.java.simpleName
                )
            }
            false
        }
    }

    fun stopService() {
        val intent = Intent(context, BlockerForegroundService::class.java)
        context.stopService(intent)
    }

    fun triggerImmediateReconcile() {
        if (!preferencesRepository.config.value.isEnabled) return
        val intent = Intent(context, BlockerForegroundService::class.java).apply {
            action = BlockerForegroundService.ACTION_RECONCILE_NOW
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: Exception) {
            // If OS blocks background start, health banner shows restart action.
        }
    }
}
