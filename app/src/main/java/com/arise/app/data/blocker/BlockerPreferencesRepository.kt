package com.arise.app.data.blocker

import android.content.Context
import android.content.SharedPreferences
import com.arise.app.domain.blocker.EssentialWhitelist
import com.arise.app.domain.model.BlockerConfig
import com.arise.app.domain.model.ServiceHealthState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlockerPreferencesRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<BlockerConfig> = _config.asStateFlow()

    private val _serviceHealth = MutableStateFlow(ServiceHealthState())
    val serviceHealth: StateFlow<ServiceHealthState> = _serviceHealth.asStateFlow()

    fun setMonitoringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _config.update { it.copy(isEnabled = enabled) }
    }

    fun setPollingIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(
            BlockerConfig.MIN_POLLING_INTERVAL_SECONDS,
            BlockerConfig.MAX_POLLING_INTERVAL_SECONDS
        )
        prefs.edit().putInt(KEY_POLL_INTERVAL_SECONDS, clamped).apply()
        _config.update { it.copy(pollingIntervalSeconds = clamped) }
    }

    fun toggleRestrictedPackage(
        packageName: String,
        dynamicEssentialPackages: Set<String>
    ) {
        if (EssentialWhitelist.isEssential(packageName, dynamicEssentialPackages)) return
        val updated = _config.value.restrictedPackages.toMutableSet()
        if (!updated.add(packageName)) {
            updated.remove(packageName)
        }
        saveRestrictedPackages(updated)
    }

    fun setDarkTheme(isDark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, isDark).apply()
        _config.update { it.copy(isDarkTheme = isDark) }
    }

    fun resetToDefaults() {
        prefs.edit().clear().apply()
        _config.value = readConfig()
    }

    fun updateServiceHealth(transform: (ServiceHealthState) -> ServiceHealthState) {
        _serviceHealth.update(transform)
    }

    private fun saveRestrictedPackages(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_RESTRICTED_PACKAGES, packages).apply()
        _config.update { it.copy(restrictedPackages = packages) }
    }

    private fun readConfig(): BlockerConfig {
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val interval = prefs.getInt(
            KEY_POLL_INTERVAL_SECONDS,
            BlockerConfig.DEFAULT_POLLING_INTERVAL_SECONDS
        ).coerceIn(
            BlockerConfig.MIN_POLLING_INTERVAL_SECONDS,
            BlockerConfig.MAX_POLLING_INTERVAL_SECONDS
        )
        val storedSet = prefs.getStringSet(KEY_RESTRICTED_PACKAGES, emptySet())
            ?.filterNot { EssentialWhitelist.isEssential(it) }
            ?.toSet()
            ?: emptySet()
        val isDark = prefs.getBoolean(KEY_DARK_THEME, true)
        return BlockerConfig(
            isEnabled = enabled,
            pollingIntervalSeconds = interval,
            restrictedPackages = storedSet,
            isDarkTheme = isDark
        )
    }

    private companion object {
        const val PREFS_NAME = "arise_phase0_blocker_prefs"
        const val KEY_ENABLED = "monitoring_enabled"
        const val KEY_POLL_INTERVAL_SECONDS = "poll_interval_seconds"
        const val KEY_RESTRICTED_PACKAGES = "restricted_packages"
        const val KEY_DARK_THEME = "dark_theme"
    }
}
