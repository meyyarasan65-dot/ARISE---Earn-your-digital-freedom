package com.arise.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalAriseSemanticColors = staticCompositionLocalOf { DarkSemanticColors }

object AriseTheme {
    val colors: AriseSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAriseSemanticColors.current
}

@Composable
fun AriseTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) AriseDarkColorScheme else AriseLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalAriseSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AriseTypography,
            content = content
        )
    }
}
