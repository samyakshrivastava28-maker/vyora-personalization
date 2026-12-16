package com.prismstudio.personalization.feature.creator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.VyoraSurfaceStyle
import com.prismstudio.personalization.core.model.LiquidGlassLook

@Composable
fun CreatorScreen(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                Text("Create", style = MaterialTheme.typography.displaySmall)
                Text(
                    "Upcoming creation engines (M5–M8). Existing wallpaper & widget flows live in their tabs.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.DOME,
                surfaceStyle = VyoraSurfaceStyle.GLASS,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                    Text("Widget Visual Editor • Planned M5", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Per-instance glass, typography, spacing, and data-source customization.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.PRISM,
                surfaceStyle = VyoraSurfaceStyle.GRADIENT,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                    Text("Depth Wallpaper Studio • Planned M8", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "On-device subject segmentation, manual mask correction, layered clock & gyro parallax.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
