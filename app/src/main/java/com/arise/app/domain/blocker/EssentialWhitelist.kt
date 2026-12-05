package com.arise.app.domain.blocker

/**
 * Essential apps that ARISE must never restrict or block, enforced in code.
 */
object EssentialWhitelist {
    const val ARISE_PACKAGE = "com.arise.app"

    private val staticEssentialPackages = setOf(
        ARISE_PACKAGE,
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.android.mms",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.google.android.apps.maps",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller"
    )

    fun isEssential(
        packageName: String,
        dynamicEssentialPackages: Set<String> = emptySet()
    ): Boolean {
        if (packageName.isBlank()) return true
        return packageName in staticEssentialPackages || packageName in dynamicEssentialPackages
    }
}
