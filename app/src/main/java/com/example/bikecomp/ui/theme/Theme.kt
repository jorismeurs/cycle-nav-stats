package com.example.bikecomp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = PanelText,
    onPrimary = PanelBlack,
    secondary = PanelBlue,
    onSecondary = PanelBlack,
    tertiary = PanelOrange,
    onTertiary = PanelBlack,
    background = PanelBlack,
    onBackground = PanelText,
    surface = PanelCharcoal,
    onSurface = PanelText,
    surfaceVariant = PanelSurface,
    onSurfaceVariant = PanelTextSecondary,
    outline = PanelBorder,
    outlineVariant = PanelBorder
)

private val LightColorScheme = lightColorScheme(
    primary = PanelBlack,
    onPrimary = PanelText,
    secondary = PanelBlue,
    onSecondary = PanelBlack,
    tertiary = PanelOrange,
    onTertiary = PanelBlack,
    background = Color(0xFFF4F4F0),
    onBackground = PanelBlack,
    surface = Color(0xFFFFFFFF),
    onSurface = PanelBlack,
    outline = PanelBorder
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
