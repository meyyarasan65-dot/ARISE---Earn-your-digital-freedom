package com.arise.app.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import android.telecom.TelecomManager
import com.arise.app.domain.blocker.EssentialWhitelist
import com.arise.app.domain.model.InstalledAppInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InstalledAppsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val packageManager: PackageManager = context.packageManager
    private val cacheMutex = Mutex()
    @Volatile
    private var cachedLaunchableApps: List<InstalledAppInfo>? = null

    fun resolveDynamicEssentialPackages(): Set<String> {
        val essentials = mutableSetOf<String>()

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName }
            .forEach { essentials.add(it) }

        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        telecom?.defaultDialerPackage?.let { essentials.add(it) }

        Telephony.Sms.getDefaultSmsPackage(context)?.let { essentials.add(it) }

        return essentials
    }

    suspend fun getLaunchableApps(forceRefresh: Boolean = false): List<InstalledAppInfo> {
        if (!forceRefresh) {
            cachedLaunchableApps?.let { return it }
        }
        return cacheMutex.withLock {
            if (!forceRefresh) {
                cachedLaunchableApps?.let { return@withLock it }
            }
            val loaded = withContext(Dispatchers.IO) {
                val dynamicEssentials = resolveDynamicEssentialPackages()
                val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolved = packageManager.queryIntentActivities(launcherIntent, 0)

                resolved.asSequence()
                    .mapNotNull { info ->
                        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                        val label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                            .ifBlank { pkg }
                        InstalledAppInfo(
                            packageName = pkg,
                            label = label,
                            isEssential = EssentialWhitelist.isEssential(pkg, dynamicEssentials)
                        )
                    }
                    .distinctBy { it.packageName }
                    .filterNot { it.packageName == EssentialWhitelist.ARISE_PACKAGE }
                    .sortedWith(compareBy<InstalledAppInfo> { it.isEssential }.thenBy { it.label.lowercase() })
                    .toList()
            }
            cachedLaunchableApps = loaded
            loaded
        }
    }

    fun getAppLabel(packageName: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString().ifBlank { packageName }
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
