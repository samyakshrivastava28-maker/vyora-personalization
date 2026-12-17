package com.prismstudio.personalization.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class StudioThemeMode {
    DARK,
    AMOLED,
    LIGHT,
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioColors.CyanPrism,
    onPrimary = Color(0xFF041019),
    secondary = StudioColors.VioletPulse,
    onSecondary = Color.White,
    tertiary = StudioColors.EmeraldMint,
    background = Color(0xFF07090F),
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.SurfaceElevated,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.SurfaceGlass,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.GlassBorder,
    error = StudioColors.CoralError,
)

private val StudioLightColorScheme = lightColorScheme(
    primary = Color(0xFF0F172A),
    onPrimary = Color.White,
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    tertiary = Color(0xFF7C3AED),
    background = Color(0xFFF3F5F9),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE5E9F2),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0x330F172A),
    error = Color(0xFFDC2626),
)

@Composable
fun StudioTheme(
    amoledMode: Boolean = false,
    themeMode: StudioThemeMode = if (amoledMode) StudioThemeMode.AMOLED else StudioThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val scheme = when (themeMode) {
        StudioThemeMode.AMOLED -> StudioDarkColorScheme.copy(
            background = StudioColors.AmoledBlack,
            surface = StudioColors.AmoledBlack,
        )
        StudioThemeMode.DARK -> StudioDarkColorScheme
        StudioThemeMode.LIGHT -> StudioLightColorScheme
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = StudioTypography,
        content = content,
    )
}
