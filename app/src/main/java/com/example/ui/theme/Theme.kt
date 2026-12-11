package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DanzzyDarkColorScheme = darkColorScheme(
    primary = ElectricPurple,
    onPrimary = Color.White,
    primaryContainer = PurpleContainer,
    onPrimaryContainer = OnPurpleContainer,
    secondary = HyperCyan,
    onSecondary = VoidBlack,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = OnCyanContainer,
    tertiary = NeonViolet,
    onTertiary = VoidBlack,
    tertiaryContainer = CardSurfaceElevated,
    onTertiaryContainer = TextPrimary,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = CardSurface,
    surfaceContainerHigh = CardSurfaceElevated,
    surfaceContainerHighest = CardSurfacePressed,
    outline = CardBorder,
    outlineVariant = CardBorderSubtle,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = TextPrimary
)

@Composable
fun DanzzyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DanzzyDarkColorScheme,
        typography = DanzzyTypography,
        shapes = DanzzyShapes,
        content = content
    )
}
