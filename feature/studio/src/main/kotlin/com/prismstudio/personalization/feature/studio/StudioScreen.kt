package com.prismstudio.personalization.feature.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.prismstudio.personalization.core.common.DeviceCapabilities
import com.prismstudio.personalization.core.data.StudioProjectRepository
import com.prismstudio.personalization.core.data.UserPreferences
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.StudioThemeMode
import com.prismstudio.personalization.core.designsystem.VyoraSurfaceStyle
import com.prismstudio.personalization.core.model.LiquidGlassLook
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    capabilities: DeviceCapabilities,
    preferences: UserPreferences,
    onSelectThemeMode: (String) -> Unit,
    studioProjectRepository: StudioProjectRepository? = null,
    onOpenWallpapers: () -> Unit = {},
    onOpenWidgets: () -> Unit = {},
    onOpenCreate: () -> Unit = {},
    notificationsSlot: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val projects by (studioProjectRepository?.observeAll()
        ?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })

    var filterType by remember { mutableStateOf("ALL") }
    var showAdvancedSettings by remember { mutableStateOf(false) }

    val filteredProjects = remember(projects, filterType) {
        when (filterType) {
            "WALLPAPERS" -> projects.filter { it.projectType in setOf("LIVE_SCENE", "WALLPAPER_DRAFT", "DEPTH_COMPOSITION") }
            "WIDGETS" -> projects.filter { it.projectType == "WIDGET_DRAFT" }
            else -> projects
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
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
                Text("My Studio", style = MaterialTheme.typography.displaySmall)
                Text(
                    "Your saved wallpapers, widgets, drafts, and theme preferences.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Library Filter
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All (${projects.size})", "WALLPAPERS" to "Wallpapers", "WIDGETS" to "Widgets").forEach { (id, label) ->
                    FilterChip(
                        selected = filterType == id,
                        onClick = { filterType = id },
                        label = { Text(label) },
                    )
                }
            }
        }

        // Personal Library Items or Clean Empty State
        if (filteredProjects.isEmpty()) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    look = LiquidGlassLook.FROST,
                    surfaceStyle = VyoraSurfaceStyle.GLASS,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                        Text("Your Studio Library is Empty", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Customize a wallpaper, save a widget draft, or create a 3D depth scene to see your saved items here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenWallpapers,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) { Text("Browse Wallpapers") }
                            OutlinedButton(onClick = onOpenWidgets) { Text("Widgets") }
                        }
                    }
                }
            }
        } else {
            items(filteredProjects, key = { it.id }) { entity ->
                val friendlyType = when (entity.projectType) {
                    "LIVE_SCENE" -> "Active Live Wallpaper"
                    "WALLPAPER_DRAFT" -> "Wallpaper Draft"
                    "WIDGET_DRAFT" -> "Widget Draft"
                    "DEPTH_COMPOSITION" -> "Depth Creation"
                    else -> entity.projectType.replace('_', ' ')
                }
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    look = LiquidGlassLook.FROST,
                    surfaceStyle = VyoraSurfaceStyle.GLASS,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                        Text(friendlyType, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(entity.name, style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    when (entity.projectType) {
                                        "WIDGET_DRAFT" -> onOpenWidgets()
                                        "DEPTH_COMPOSITION" -> onOpenCreate()
                                        else -> onOpenWallpapers()
                                    }
                                },
                            ) { Text("Open") }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        studioProjectRepository?.duplicateProject(
                                            sourceId = entity.id,
                                            newId = "copy-${UUID.randomUUID().toString().take(8)}",
                                            newName = "${entity.name} Copy",
                                        )
                                    }
                                },
                            ) { Text("Duplicate") }
                            OutlinedButton(
                                onClick = {
                                    scope.launch { studioProjectRepository?.deleteProject(entity.id) }
                                },
                            ) { Text("Delete") }
                        }
                    }
                }
            }
        }

        // Appearance Mode (accessible, compact)
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.FROST,
                surfaceStyle = VyoraSurfaceStyle.NORMAL,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Text("Appearance Mode", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        // Contextual Notifications Opt-In
        item { notificationsSlot() }

        // Settings -> Advanced -> Device Compatibility (hidden by default)
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.FROST,
                surfaceStyle = VyoraSurfaceStyle.NORMAL,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Advanced Settings", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Device compatibility & graphics capabilities",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { showAdvancedSettings = !showAdvancedSettings }) {
                            Text(if (showAdvancedSettings) "Hide" else "Show")
                        }
                    }
                    if (showAdvancedSettings) {
                        Text(
                            "${capabilities.manufacturer} ${capabilities.model} • Android API ${capabilities.sdkInt}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "RAM: ${capabilities.totalRamMb} MB • GLES ${capabilities.glesVersionMajor}.x • Gyroscope: ${capabilities.hasGyroscope}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "RuntimeShader: ${capabilities.supportsRuntimeShader} • RenderEffect Blur: ${capabilities.supportsRenderEffect}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Quality Profile: ${preferences.qualityProfile} (Recommended: ${capabilities.recommendedQualityProfile})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
