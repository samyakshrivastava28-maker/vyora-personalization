package com.prismstudio.personalization.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioColors
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.VyoraSurfaceStyle
import com.prismstudio.personalization.core.model.LiquidGlassLook
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun DiscoverScreen(
    permissionsSlot: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hazeState = remember { HazeState() }
    var selectedSurfaceStyle by remember { mutableStateOf(VyoraSurfaceStyle.GLASS) }

    Box(modifier = modifier.fillMaxSize()) {
        // Atmospheric gradient backdrop marked as hazeSource for real-time backdrop blur proof
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            StudioColors.CyanPrism.copy(alpha = 0.22f),
                            StudioColors.VioletPulse.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                ),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(StudioSpacing.md),
            verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                    Text("VYORA", style = MaterialTheme.typography.displaySmall)
                    Text(
                        "YOUR SCREEN. YOUR UNIVERSE. • A PRODUCT BY S WEB HUB",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            item { permissionsSlot() }

            // Interactive surface style switcher (Normal, Glass, Gradient, AMOLED, Custom)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                    Text("Surface Material Preview", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VyoraSurfaceStyle.entries.forEach { style ->
                            FilterChip(
                                selected = selectedSurfaceStyle == style,
                                onClick = { selectedSurfaceStyle = style },
                                label = { Text(style.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                }
            }

            // Hero card demonstrating Haze real-time backdrop blur vs Normal/Gradient/AMOLED/Custom
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    StudioColors.CyanPrism.copy(alpha = 0.55f),
                                    StudioColors.VioletPulse.copy(alpha = 0.65f),
                                    StudioColors.SolarGold.copy(alpha = 0.45f),
                                ),
                            ),
                        ),
                ) {
                    LiquidGlassCard(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(StudioSpacing.md),
                        look = LiquidGlassLook.PRISM,
                        surfaceStyle = selectedSurfaceStyle,
                        hazeState = hazeState,
                        interactive = true,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                            Text(
                                "Liquid Glass • ${selectedSurfaceStyle.name}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Real-time Haze backdrop sampling paired with calibrated charles-liquid-glass rim physics.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    look = LiquidGlassLook.FROST,
                    surfaceStyle = selectedSurfaceStyle,
                    hazeState = hazeState,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                        Text("Platform Modules", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "• Wallpapers: 6 Depth & Liquid Glass presets + Gallery Picker + OpenGL Live Clock\n" +
                                "• Widgets: 4×2 Glass Clock + 2×2 Glass Battery Ring\n" +
                                "• Studio: Device capabilities & Dark / AMOLED / Light themes",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}
