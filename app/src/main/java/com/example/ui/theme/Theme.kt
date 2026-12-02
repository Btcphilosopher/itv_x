package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VistaXDarkColorScheme = darkColorScheme(
    primary = AccentLime,
    onPrimary = DarkBackground,
    secondary = VioletGlow,
    background = DarkBackground,
    surface = DarkSurface,
    onSurface = PrimaryText,
    onBackground = PrimaryText,
    outline = BorderColor
)

@Composable
fun VistaXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VistaXDarkColorScheme,
        typography = VistaXTypography,
        content = content
    )
}
