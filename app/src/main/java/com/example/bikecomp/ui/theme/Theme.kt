package com.example.bikecomp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = DuraText,
    onPrimary = DuraBlack,
    secondary = DuraBlue,
    onSecondary = DuraBlack,
    tertiary = DuraOrange,
    onTertiary = DuraBlack,
    background = DuraBlack,
    onBackground = DuraText,
    surface = DuraCharcoal,
    onSurface = DuraText,
    surfaceVariant = DuraSurface,
    onSurfaceVariant = DuraTextSecondary,
    outline = DuraBorder,
    outlineVariant = DuraBorder
)

private val LightColorScheme = lightColorScheme(
    primary = DuraBlack,
    onPrimary = DuraText,
    secondary = DuraBlue,
    onSecondary = DuraBlack,
    tertiary = DuraOrange,
    onTertiary = DuraBlack,
    background = Color(0xFFF4F4F0),
    onBackground = DuraBlack,
    surface = Color(0xFFFFFFFF),
    onSurface = DuraBlack,
    outline = DuraBorder
)

@Composable
fun BikeCompTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}