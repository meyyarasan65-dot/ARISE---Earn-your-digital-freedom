package com.arise.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
fun AriseTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) AriseDarkColorScheme else AriseLightColorScheme
    MaterialTheme(
        colorScheme = scheme,
        typography = AriseTypography,
        content = content
    )
}
