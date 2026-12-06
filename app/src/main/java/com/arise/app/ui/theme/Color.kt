package com.arise.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val LimeDark = AriseColors.AriseLime
val LimeOnDark = AriseColors.AriseOnLime
val LimeLight = AriseColors.AriseLimeLight

val VioletDark = AriseColors.AriseViolet
val VioletOnDark = AriseColors.AriseOnViolet
val VioletLight = AriseColors.AriseVioletLight

val RedWarning = AriseColors.AriseRed
val RedLightText = AriseColors.AriseRedLight

val BlueFocus = AriseColors.AriseBlue
val BlueOnDark = AriseColors.AriseOnBlue
val BlueLightText = AriseColors.AriseBlueLight

val DarkBackground = AriseColors.AriseVoidBlack
val DarkSurface = AriseColors.AriseCardDark
val DarkSurfaceElevated = AriseColors.AriseCardElevatedDark
val DarkOnSurface = AriseColors.AriseTextPrimaryDark
val DarkGreySecondary = AriseColors.AriseGrey
val DarkGreyInactive = Color(0xFF5C6372)
val DarkOutline = AriseColors.AriseOutlineDark

val LightBackground = AriseColors.AriseBackgroundLight
val LightSurface = AriseColors.AriseCardLight
val LightSurfaceElevated = AriseColors.AriseCardElevatedLight
val LightOnSurface = AriseColors.AriseTextPrimaryLight
val LightGreySecondary = AriseColors.AriseGreyLight
val LightGreyInactive = Color(0xFF9AA3B2)
val LightOutline = AriseColors.AriseOutlineLight

// Backward-compatible semantic aliases used across screens
val StatusHealthy = LimeDark
val StatusWarning = RedWarning
val StatusDanger = RedWarning

@Immutable
data class AriseSemanticColors(
    val workoutLime: Color,
    val onWorkoutLime: Color,
    val xpViolet: Color,
    val onXpViolet: Color,
    val warningRed: Color,
    val focusBlue: Color,
    val focusBlueVibrant: Color,
    val secondaryGrey: Color,
    val inactiveGrey: Color
)

val DarkSemanticColors = AriseSemanticColors(
    workoutLime = LimeDark,
    onWorkoutLime = LimeOnDark,
    xpViolet = VioletDark,
    onXpViolet = VioletOnDark,
    warningRed = RedWarning,
    focusBlue = BlueFocus,
    focusBlueVibrant = BlueFocus,
    secondaryGrey = DarkGreySecondary,
    inactiveGrey = DarkGreyInactive
)

val LightSemanticColors = AriseSemanticColors(
    workoutLime = LimeLight,
    onWorkoutLime = Color.White,
    xpViolet = VioletLight,
    onXpViolet = Color.White,
    warningRed = RedLightText,
    focusBlue = BlueLightText,
    focusBlueVibrant = BlueFocus,
    secondaryGrey = LightGreySecondary,
    inactiveGrey = LightGreyInactive
)

val AriseDarkColorScheme = darkColorScheme(
    primary = LimeDark,
    onPrimary = LimeOnDark,
    primaryContainer = Color(0xFF223308),
    onPrimaryContainer = LimeDark,
    secondary = BlueFocus,
    onSecondary = BlueOnDark,
    secondaryContainer = Color(0xFF0A2B40),
    onSecondaryContainer = BlueFocus,
    tertiary = VioletDark,
    onTertiary = VioletOnDark,
    tertiaryContainer = Color(0xFF251542),
    onTertiaryContainer = VioletDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkGreySecondary,
    outline = DarkOutline,
    error = RedWarning,
    onError = Color.White
)

val AriseLightColorScheme = lightColorScheme(
    primary = LimeLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F6CE),
    onPrimaryContainer = Color(0xFF254200),
    secondary = BlueLightText,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF3FF),
    onSecondaryContainer = Color(0xFF004B75),
    tertiary = VioletLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE4FF),
    onTertiaryContainer = Color(0xFF3E108C),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightGreySecondary,
    outline = LightOutline,
    error = RedLightText,
    onError = Color.White
)
