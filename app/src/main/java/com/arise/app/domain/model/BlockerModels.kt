package com.arise.app.domain.model

data class BlockerConfig(
    val isEnabled: Boolean = false,
    val pollingIntervalSeconds: Int = DEFAULT_POLLING_INTERVAL_SECONDS,
    val restrictedPackages: Set<String> = emptySet(),
    val isDarkTheme: Boolean = true
) {
    companion object {
        const val MIN_POLLING_INTERVAL_SECONDS = 2
        const val DEFAULT_POLLING_INTERVAL_SECONDS = 3
        const val MAX_POLLING_INTERVAL_SECONDS = 10
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isEssential: Boolean
)

data class ServiceHealthState(
    val isRunning: Boolean = false,
    val isScreenOn: Boolean = true,
    val isPollingActive: Boolean = false,
    val lastPollElapsedMs: Long? = null,
    val lastForegroundPackage: String? = null,
    val lastBlockedPackage: String? = null,
    val startFailureReason: String? = null
)
