package com.prismstudio.personalization.feature.creator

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
fun CreatorScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        Text("Create", style = MaterialTheme.typography.displaySmall)
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            look = LiquidGlassLook.DOME,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                Text("Wallpaper, Depth & 3D Studio", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Image editor, Depth layer composer, Liquid Glass scenes & AI Studio (M5–M7).",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
