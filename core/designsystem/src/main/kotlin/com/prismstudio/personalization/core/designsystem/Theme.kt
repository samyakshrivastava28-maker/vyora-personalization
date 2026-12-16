package com.prismstudio.personalization.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioColors.CyanPrism,
    onPrimary = StudioColors.ObsidianBg,
    secondary = StudioColors.VioletPulse,
    onSecondary = StudioColors.TextPrimary,
    tertiary = StudioColors.EmeraldMint,
    background = StudioColors.ObsidianBg,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.SurfaceElevated,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.SurfaceGlass,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.GlassBorder,
    error = StudioColors.CoralError,
)

@Composable
fun StudioTheme(
    amoledMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = if (amoledMode) {
        StudioDarkColorScheme.copy(
            background = StudioColors.AmoledBlack,
            surface = StudioColors.AmoledBlack,
        )
    } else {
        StudioDarkColorScheme
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = StudioTypography,
        content = content,
    )
}
