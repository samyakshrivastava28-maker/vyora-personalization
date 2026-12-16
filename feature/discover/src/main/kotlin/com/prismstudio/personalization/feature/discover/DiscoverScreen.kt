package com.prismstudio.personalization.feature.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.model.LiquidGlassLook

@Composable
fun DiscoverScreen(
    permissionsSlot: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        Text("VYORA", style = MaterialTheme.typography.displaySmall)
        permissionsSlot()
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            look = LiquidGlassLook.PRISM,
            interactive = true,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                Text("Your Screen. Your Universe.", style = MaterialTheme.typography.titleMedium)
                Text(
                    "A product by S Web Hub • Explore Liquid Glass wallpapers, real Android widgets, and upcoming 3D & Depth engines.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
