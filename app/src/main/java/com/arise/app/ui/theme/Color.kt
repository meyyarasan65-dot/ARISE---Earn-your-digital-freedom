package com.arise.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val AriseAccent = Color(0xFFE2B74B)
val AriseAccentDark = Color(0xFF1A1405)

val DarkBackground = Color(0xFF0A0B0D)
val DarkSurface = Color(0xFF121418)
val DarkSurfaceElevated = Color(0xFF1A1D23)
val DarkOnSurface = Color(0xFFF3F4F6)
val DarkMuted = Color(0xFF9096A2)
val DarkOutline = Color(0xFF262A33)

val LightBackground = Color(0xFFF7F7F5)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFEEEEEC)
val LightOnSurface = Color(0xFF111317)
val LightMuted = Color(0xFF636873)
val LightOutline = Color(0xFFDCDDE2)

val StatusHealthy = Color(0xFF4CAF7D)
val StatusWarning = Color(0xFFE29D4B)
val StatusDanger = Color(0xFFD95B5B)

val AriseDarkColorScheme = darkColorScheme(
    primary = AriseAccent,
    onPrimary = AriseAccentDark,
    secondary = AriseAccent,
    onSecondary = AriseAccentDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkMuted,
    outline = DarkOutline,
    error = StatusDanger,
    onError = Color.White
)

val AriseLightColorScheme = lightColorScheme(
    primary = Color(0xFFB58922),
    onPrimary = Color.White,
    secondary = Color(0xFFB58922),
    onSecondary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightMuted,
    outline = LightOutline,
    error = StatusDanger,
    onError = Color.White
)
