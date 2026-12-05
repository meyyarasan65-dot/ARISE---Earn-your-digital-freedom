package com.arise.app.core.permissions

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class PermissionStatusSnapshot(
    val usageAccessGranted: Boolean,
    val overlayGranted: Boolean,
    val notificationsGranted: Boolean,
    val batteryOptimizationIgnored: Boolean
) {
    val coreBlockingReady: Boolean
        get() = usageAccessGranted && overlayGranted

    val allRecommendedGranted: Boolean
        get() = usageAccessGranted && overlayGranted && notificationsGranted && batteryOptimizationIgnored
}

data class OemBackgroundGuidance(
    val manufacturerLabel: String,
    val steps: List<String>
)

@Singleton
class PermissionHelper @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun snapshot(): PermissionStatusSnapshot {
        return PermissionStatusSnapshot(
            usageAccessGranted = hasUsageAccess(),
            overlayGranted = hasOverlayPermission(),
            notificationsGranted = hasNotificationPermission(),
            batteryOptimizationIgnored = isIgnoringBatteryOptimizations()
        )
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayPermission(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun usageAccessIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }.takeIf { it.resolveActivity(context.packageManager) != null }
            ?: Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }

    fun overlayPermissionIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun notificationSettingsIntent(): Intent {
        return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun batteryOptimizationIntent(): Intent {
        val directIntent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (directIntent.resolveActivity(context.packageManager) != null) {
            directIntent
        } else {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun appDetailsSettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun oemBackgroundGuidance(): OemBackgroundGuidance {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val lower = manufacturer.lowercase()
        return when {
            lower.contains("xiaomi") || lower.contains("redmi") || lower.contains("poco") -> OemBackgroundGuidance(
                manufacturerLabel = "Xiaomi / HyperOS / MIUI",
                steps = listOf(
                    "Open Settings -> Apps -> Manage apps -> ARISE.",
                    "Enable Autostart.",
                    "Set Battery saver to 'No restrictions'.",
                    "In Recents, pull down or lock ARISE if your launcher clears background tasks."
                )
            )
            lower.contains("samsung") -> OemBackgroundGuidance(
                manufacturerLabel = "Samsung One UI",
                steps = listOf(
                    "Open Settings -> Apps -> ARISE -> Battery -> Unrestricted.",
                    "Open Settings -> Battery -> Background usage limits and add ARISE to 'Never auto sleeping apps'."
                )
            )
            lower.contains("oppo") || lower.contains("realme") || lower.contains("oneplus") -> OemBackgroundGuidance(
                manufacturerLabel = "Oppo / Realme / OnePlus",
                steps = listOf(
                    "Open App info for ARISE -> Battery usage.",
                    "Enable 'Allow background activity' and 'Allow auto-launch' (if available).",
                    "Lock ARISE in the recent apps switcher so swipe-clear does not stop enforcement."
                )
            )
            lower.contains("vivo") || lower.contains("iqoo") -> OemBackgroundGuidance(
                manufacturerLabel = "Vivo / iQOO",
                steps = listOf(
                    "Open iManager or Settings -> Apps -> ARISE.",
                    "Enable Autostart and set Battery usage to 'High background power consumption'."
                )
            )
            else -> OemBackgroundGuidance(
                manufacturerLabel = manufacturer.ifBlank { "Android device" },
                steps = listOf(
                    "Open App info -> Battery and choose 'Unrestricted'.",
                    "If your device has an Autostart or Background launch toggle, enable it for ARISE."
                )
            )
        }
    }
}
