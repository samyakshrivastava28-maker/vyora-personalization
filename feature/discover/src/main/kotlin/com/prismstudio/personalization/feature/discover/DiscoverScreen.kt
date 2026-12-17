package com.prismstudio.personalization.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
    onOpenWallpapers: () -> Unit = {},
    onOpenWidgets: () -> Unit = {},
    onOpenCreate: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hazeState = remember { HazeState() }
    var selectedSurfaceStyle by remember { mutableStateOf(VyoraSurfaceStyle.GLASS) }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            StudioColors.CyanPrism.copy(alpha = 0.18f),
                            StudioColors.VioletPulse.copy(alpha = 0.12f),
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                ),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = StudioSpacing.md,
                end = StudioSpacing.md,
                top = StudioSpacing.md,
                bottom = 96.dp,
            ),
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

            // Editorial Featured Collection Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(188.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    StudioColors.CyanPrism.copy(alpha = 0.34f),
                                    StudioColors.VioletPulse.copy(alpha = 0.38f),
                                    StudioColors.SurfaceElevated,
                                ),
                            ),
                        )
                        .border(1.dp, StudioColors.GlassBorder, RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenWallpapers)
                        .padding(StudioSpacing.lg),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart),
                        verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs),
                    ) {
                        Text(
                            "FEATURED COLLECTION",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "Aurora Titanium & Obsidian Waves",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            "3D depth scenes with live clock designs & optical glass.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onOpenWallpapers,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.CyanPrism,
                                contentColor = Color.Black,
                            ),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text("Explore Wallpapers", color = Color.Black)
                        }
                    }
                }
            }

            // Quick Destination Discovery Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Text("Explore VYORA", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
                    ) {
                        DiscoverQuickTile(
                            title = "Widgets",
                            subtitle = "Clocks, Weather & Markets",
                            onClick = onOpenWidgets,
                            modifier = Modifier.weight(1f),
                        )
                        DiscoverQuickTile(
                            title = "Create",
                            subtitle = "3D Shapes & Depth Photos",
                            onClick = onOpenCreate,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
                    ) {
                        DiscoverQuickTile(
                            title = "Wallpapers",
                            subtitle = "3D Spatial & Live Clock",
                            onClick = onOpenWallpapers,
                            modifier = Modifier.weight(1f),
                        )
                        DiscoverQuickTile(
                            title = "My Studio",
                            subtitle = "Saved Drafts & Themes",
                            onClick = onOpenStudio,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Interactive Material Preview (scrollable chip row so labels never clip)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                    Text("Surface Material Style", style = MaterialTheme.typography.titleMedium)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(VyoraSurfaceStyle.entries) { style ->
                            FilterChip(
                                selected = selectedSurfaceStyle == style,
                                onClick = { selectedSurfaceStyle = style },
                                label = {
                                    Text(
                                        style.name.lowercase().replaceFirstChar { it.uppercase() },
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        look = LiquidGlassLook.PRISM,
                        surfaceStyle = selectedSurfaceStyle,
                        hazeState = hazeState,
                        interactive = true,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                            Text(
                                "Material • ${selectedSurfaceStyle.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Switch styles across wallpapers and widgets—choose clear optical glass, frosted surfaces, gradients, or pure AMOLED black.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverQuickTile(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        modifier = modifier.clickable(onClick = onClick),
        look = LiquidGlassLook.FROST,
        surfaceStyle = VyoraSurfaceStyle.GLASS,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
