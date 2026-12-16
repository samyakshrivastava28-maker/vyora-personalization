package com.prismstudio.personalization.feature.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.prismstudio.personalization.core.common.DeviceCapabilities
import com.prismstudio.personalization.core.data.UserPreferences
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.model.LiquidGlassLook

@Composable
fun StudioScreen(
    capabilities: DeviceCapabilities,
    preferences: UserPreferences,
    onToggleAmoled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        Text("My Studio", style = MaterialTheme.typography.displaySmall)

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            look = LiquidGlassLook.FROST,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AMOLED Pure Black", style = MaterialTheme.typography.titleMedium)
                    Text("Use true #000000 surfaces across Studio UI", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = preferences.amoledMode,
                    onCheckedChange = onToggleAmoled,
                )
            }
        }

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            look = LiquidGlassLook.FROST,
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
                    "Recommended Profile: ${capabilities.recommendedQualityProfile} (Active: ${preferences.qualityProfile})",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
