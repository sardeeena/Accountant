package com.example.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

@Composable
fun AccountantProTheme(
    content: @Composable () -> Unit,
) {
    val extendedColors = AccountantExtendedColors()
    CompositionLocalProvider(LocalAccountantColors provides extendedColors) {
        MaterialTheme(
            colorScheme = AccountantLightColorScheme,
            typography = AccountantTypography,
            shapes = AccountantShapes,
            content = content,
        )
    }
}

object AccountantTheme {
    val colors: AccountantExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAccountantColors.current
}
