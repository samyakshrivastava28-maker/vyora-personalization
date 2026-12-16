package com.prismstudio.personalization.feature.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.prismstudio.personalization.core.common.DeviceCapabilities
import com.prismstudio.personalization.core.data.UserPreferences
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.StudioThemeMode
import com.prismstudio.personalization.core.designsystem.VyoraSurfaceStyle
import com.prismstudio.personalization.core.model.LiquidGlassLook

@Composable
fun StudioScreen(
    capabilities: DeviceCapabilities,
    preferences: UserPreferences,
    onSelectThemeMode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                Text("My Studio", style = MaterialTheme.typography.displaySmall)
                Text("Theme surface mode & verified device capabilities.", style = MaterialTheme.typography.bodyMedium)
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.FROST,
                surfaceStyle = VyoraSurfaceStyle.NORMAL,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Text("Appearance Mode", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StudioThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeModeName == mode.name,
                                onClick = { onSelectThemeMode(mode.name) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.FROST,
                surfaceStyle = VyoraSurfaceStyle.GLASS,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                    Text("Device Compatibility", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${capabilities.manufacturer} ${capabilities.model} • API ${capabilities.sdkInt}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "RAM: ${capabilities.totalRamMb} MB • GLES ${capabilities.glesVersionMajor}.x • Gyro: ${capabilities.hasGyroscope}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "AGSL RuntimeShader: ${capabilities.supportsRuntimeShader} • RenderEffect Blur: ${capabilities.supportsRenderEffect}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Recommended Quality: ${capabilities.recommendedQualityProfile} (Active: ${preferences.qualityProfile})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
