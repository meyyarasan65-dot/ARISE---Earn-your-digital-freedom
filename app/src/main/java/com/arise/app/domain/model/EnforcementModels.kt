package com.arise.app.domain.model

enum class RestrictedAppCategory(val displayName: String) {
    SOCIAL("Social"),
    VIDEO("Video"),
    GAMES("Games"),
    ENTERTAINMENT("Entertainment"),
    BROWSER("Browser"),
    OTHER("Other")
}

data class RestrictedApp(
    val packageName: String,
    val appLabel: String,
    val category: RestrictedAppCategory = RestrictedAppCategory.OTHER,
    val perAppDailyCapSeconds: Int? = null,
    val addedAtEpochMs: Long = 0L
)

data class StudyWhitelistApp(
    val packageName: String,
    val appLabel: String,
    val addedAtEpochMs: Long = 0L
)

data class AppUsageDaily(
    val packageName: String,
    val appLabel: String,
    val localDate: String,
    val foregroundSeconds: Int,
    val launchCount: Int,
    val lastUsedEpochMs: Long
)

data class ManualOverrideRecord(
    val id: Long = 0L,
    val packageName: String,
    val appLabel: String,
    val localDate: String,
    val durationSeconds: Int,
    val reason: String,
    val grantedAtEpochMs: Long,
    val expiresAtElapsedMs: Long
)

data class AppUsageSummary(
    val packageName: String,
    val appLabel: String,
    val totalForegroundSeconds: Int,
    val totalLaunches: Int,
    val isRestricted: Boolean
)
