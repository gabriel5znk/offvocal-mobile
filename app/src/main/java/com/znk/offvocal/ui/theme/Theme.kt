package com.znk.offvocal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = AccentTeal,
    onPrimary = OnAccentDark,
    primaryContainer = AccentTealContainer,
    onPrimaryContainer = OnAccentTealContainer,
    secondary = TextSecondary,
    onSecondary = BackgroundDark,
    secondaryContainer = SurfaceContainerHigh,
    onSecondaryContainer = TextPrimary,
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BackgroundDark,
    surfaceContainerLow = SurfaceContainerLow,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    outline = OutlineStrong,
    outlineVariant = OutlineSubtle,
    error = ErrorRed,
    onError = OnErrorDark
)

@Composable
fun OffVocalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = OffVocalTypography,
        shapes = OffVocalShapes,
        content = content
    )
}
