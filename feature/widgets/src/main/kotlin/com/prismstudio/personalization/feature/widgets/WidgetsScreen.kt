package com.prismstudio.personalization.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.prismstudio.personalization.core.data.StudioProjectRepository
import com.prismstudio.personalization.core.data.WidgetInstanceRepository
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioColors
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.VyoraColorPicker
import com.prismstudio.personalization.core.designsystem.VyoraSurfaceStyle
import com.prismstudio.personalization.core.model.ClockDesignCatalog
import com.prismstudio.personalization.core.model.ClockFormat
import com.prismstudio.personalization.core.model.ClockMode
import com.prismstudio.personalization.core.model.ConfigJson
import com.prismstudio.personalization.core.model.LiquidGlassLook
import com.prismstudio.personalization.core.model.WeatherSnapshot
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetSurfaceStyle
import com.prismstudio.personalization.core.model.WidgetType
import com.prismstudio.personalization.core.network.PublicFeedClient
import com.prismstudio.personalization.core.network.PublicWidgetFeeds
import com.prismstudio.personalization.core.network.WeatherRepository
import com.prismstudio.personalization.engine.widget.BatteryStateReader
import com.prismstudio.personalization.engine.widget.WidgetBitmapRenderer
import com.prismstudio.personalization.engine.widget.WidgetPresetCatalog
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetsScreen(
    initialConfig: WidgetConfig = WidgetConfig(appWidgetId = 0, widgetType = WidgetType.CLOCK_DIGITAL.name),
    weatherRepository: WeatherRepository? = null,
    publicFeedClient: PublicFeedClient? = null,
    widgetRepository: WidgetInstanceRepository? = null,
    studioProjectRepository: StudioProjectRepository? = null,
    onApplyConfiguredWidget: ((WidgetConfig) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedWidgetDrafts by (studioProjectRepository?.observeByType("WIDGET_DRAFT")
        ?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    var config by remember(initialConfig.appWidgetId) { mutableStateOf(initialConfig) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var cityInput by remember(initialConfig.appWidgetId) {
        mutableStateOf(initialConfig.cityQuery.ifBlank { "New Delhi" })
    }
    var weatherSnapshot by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var publicFeeds by remember { mutableStateOf(PublicWidgetFeeds()) }

    val batteryState = remember { BatteryStateReader.read(context) }

    LaunchedEffect(config.resolvedWidgetType(), config.latitude, config.longitude) {
        val type = config.resolvedWidgetType()
        if (type == WidgetType.WEATHER && weatherRepository != null) {
            weatherSnapshot = weatherRepository.getWeather(
                latitude = config.latitude ?: 28.6139,
                longitude = config.longitude ?: 77.2090,
                cityName = config.cityQuery.ifBlank { "New Delhi" },
            )
        }
    }

    val previewBitmap = remember(config, batteryState, weatherSnapshot, publicFeeds) {
        val isSquare = config.resolvedWidgetType() == WidgetType.BATTERY ||
            config.resolvedWidgetType() == WidgetType.CLOCK_ANALOG ||
            config.clockDesignId == "DIGITAL_STACKED"
        val wPx = if (isSquare) 440 else 760
        val hPx = if (isSquare) 440 else 360
        WidgetBitmapRenderer.render(
            config = config,
            widthPx = wPx,
            heightPx = hPx,
            includeDynamicContent = true,
            batteryState = batteryState,
            weather = weatherSnapshot,
            cryptoItems = publicFeeds.cryptoItems.map { Triple(it.symbol, it.priceUsd, it.change24h) },
            dailyQuote = publicFeeds.dailyQuote,
        )
    }

    var selectedPresetId by remember { mutableStateOf(WidgetPresetCatalog.presets.first().id) }

    fun providerClassFor(type: WidgetType): String = when (type) {
        WidgetType.CLOCK_DIGITAL ->
            "com.prismstudio.personalization.widget.VyoraGlassClockWidgetProvider"
        WidgetType.CLOCK_ANALOG -> "com.prismstudio.personalization.widget.VyoraAnalogClockWidgetProvider"
        WidgetType.BATTERY -> "com.prismstudio.personalization.widget.VyoraBatteryStatusWidgetProvider"
        WidgetType.CALENDAR -> "com.prismstudio.personalization.widget.VyoraCalendarWidgetProvider"
        WidgetType.WEATHER -> "com.prismstudio.personalization.widget.VyoraWeatherWidgetProvider"
        WidgetType.WORLD_CLOCK -> "com.prismstudio.personalization.widget.VyoraWorldClockWidgetProvider"
        WidgetType.COUNTDOWN -> "com.prismstudio.personalization.widget.VyoraCountdownWidgetProvider"
        WidgetType.NOTES -> "com.prismstudio.personalization.widget.VyoraNotesWidgetProvider"
    }

    fun pinCurrentWidget() {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context.packageName, providerClassFor(config.resolvedWidgetType()))
        if (manager.isRequestPinAppWidgetSupported) {
            val ok = manager.requestPinAppWidget(provider, null, null)
            statusMsg = if (ok) {
                "Home-screen pin prompt opened for ${config.resolvedWidgetType().name}."
            } else {
                "Long-press Home screen → Widgets → VYORA."
            }
        } else {
            statusMsg = "Long-press Home screen → Widgets → VYORA."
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
                Text("Widget Studio", style = MaterialTheme.typography.displaySmall)
                Text(
                    "Customize a widget style, preview it, and add it to your home screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                statusMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Compact Widget Preview
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF04060B), Color(0xFF102A3F), Color(0xFF281242)),
                            ),
                        )
                        .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Widget Live Output Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Text(
                    "In-app preview � Launcher widgets refresh on Android's widget schedule.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Browsable Widget Preset Gallery (22 distinct presets)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                Text(
                    "Design Gallery (${WidgetPresetCatalog.presets.size} Presets)",
                    style = MaterialTheme.typography.titleMedium,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(WidgetPresetCatalog.presets, key = { it.id }) { preset ->
                        val isSelected = selectedPresetId == preset.id
                        val thumbBmp = remember(preset.id, batteryState, weatherSnapshot) {
                            val w = if (preset.isSquare) 240 else 360
                            val h = if (preset.isSquare) 240 else 180
                            WidgetBitmapRenderer.render(
                                config = preset.applyToConfig(WidgetConfig(appWidgetId = config.appWidgetId)),
                                widthPx = w,
                                heightPx = h,
                                includeDynamicContent = true,
                                batteryState = batteryState,
                                weather = weatherSnapshot,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .width(156.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF0E1320))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) StudioColors.CyanPrism else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(18.dp),
                                )
                                .clickable {
                                    selectedPresetId = preset.id
                                    config = preset.applyToConfig(config)
                                    statusMsg = "Selected ${preset.title} (${preset.sizeLabel})."
                                }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Image(
                                bitmap = thumbBmp.asImageBitmap(),
                                contentDescription = preset.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp),
                            )
                            Text(
                                preset.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) StudioColors.CyanPrism else Color.White,
                                maxLines = 1,
                            )
                            Text(
                                "${preset.sizeLabel} � ${preset.subtitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.TextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Widget Type Selector
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.FROST,
                surfaceStyle = VyoraSurfaceStyle.NORMAL,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Text("Widget Category", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WidgetType.entries.forEach { type ->
                            val label = when (type) {
                                WidgetType.CLOCK_DIGITAL -> "Digital Clock"
                                WidgetType.CLOCK_ANALOG -> "Analog Clock"
                                WidgetType.BATTERY -> "Battery"
                                WidgetType.CALENDAR -> "Calendar"
                                WidgetType.WEATHER -> "Weather"
                                WidgetType.WORLD_CLOCK -> "World Clock"
                                WidgetType.COUNTDOWN -> "Countdown"
                                WidgetType.NOTES -> "Notes"
                            }
                            FilterChip(
                                selected = config.resolvedWidgetType() == type,
                                onClick = {
                                    config = config.copy(
                                        widgetType = type.name,
                                        clockMode = if (type == WidgetType.CLOCK_ANALOG) ClockMode.ANALOG else ClockMode.DIGITAL,
                                    )
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }

        // Surface Style & Typography Controls
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.FROST,
                surfaceStyle = VyoraSurfaceStyle.GLASS,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Text("Appearance & Material", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WidgetSurfaceStyle.entries.forEach { style ->
                            FilterChip(
                                selected = config.surfaceStyle == style,
                                onClick = { config = config.copy(surfaceStyle = style) },
                                label = { Text(style.name.replace('_', ' ')) },
                            )
                        }
                    }

                    Text("Opacity (${(config.backdropOpacity * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = config.backdropOpacity,
                        onValueChange = { config = config.copy(backdropOpacity = it) },
                        valueRange = 0.25f..1.0f,
                    )

                    Text("Glass Glow / Frost (${(config.blurIntensity * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = config.blurIntensity,
                        onValueChange = { config = config.copy(blurIntensity = it) },
                        valueRange = 0.0f..1.0f,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("24-Hour Format", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = config.clockFormat == ClockFormat.HOUR_24,
                            onCheckedChange = { is24 ->
                                config = config.copy(
                                    clockFormat = if (is24) ClockFormat.HOUR_24 else ClockFormat.HOUR_12,
                                )
                            },
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SANS", "SERIF", "MONO").forEach { font ->
                            FilterChip(
                                selected = config.fontFamily == font,
                                onClick = { config = config.copy(fontFamily = font) },
                                label = { Text(font) },
                            )
                        }
                    }
                }
            }
        }

        // Full Widget Color System (HSV + Alpha + HEX + RGB)
        item {
            var widgetColorTarget by remember { mutableStateOf(0) } // 0=Text, 1=Accent, 2=Background
            val activeHex = when (widgetColorTarget) {
                0 -> config.primaryColorHex
                1 -> config.accentColorHex
                else -> config.backgroundColorHex
            }
            val defaultHex = when (widgetColorTarget) {
                0 -> 0xFFFFFFFFL
                1 -> 0xFF67E8F9L
                else -> 0xFF0A0D14L
            }
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.FROST,
                surfaceStyle = VyoraSurfaceStyle.NORMAL,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Text("Widget Color Editor", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Text", 1 to "Accent", 2 to "Surface").forEach { (idx, label) ->
                            FilterChip(
                                selected = widgetColorTarget == idx,
                                onClick = { widgetColorTarget = idx },
                                label = { Text(label) },
                            )
                        }
                    }
                    VyoraColorPicker(
                        colorHex = activeHex,
                        defaultColorHex = defaultHex,
                        onColorChange = { newHex ->
                            config = when (widgetColorTarget) {
                                0 -> config.copy(primaryColorHex = newHex)
                                1 -> config.copy(accentColorHex = newHex)
                                else -> config.copy(backgroundColorHex = newHex)
                            }
                        },
                    )
                }
            }
        }

        // Relevant Clock Design or Family-Specific Settings
        val activeType = config.resolvedWidgetType()
        if (activeType == WidgetType.CLOCK_DIGITAL || activeType == WidgetType.CLOCK_ANALOG) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    look = LiquidGlassLook.FROST,
                    surfaceStyle = VyoraSurfaceStyle.NORMAL,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                        Text("Clock Face Design", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ClockDesignCatalog.designs.filter { design ->
                                if (activeType == WidgetType.CLOCK_ANALOG) design.id.startsWith("ANALOG") else design.id.startsWith("DIGITAL")
                            }.forEach { design ->
                                FilterChip(
                                    selected = config.clockDesignId == design.id,
                                    onClick = {
                                        config = config.copy(
                                            clockDesignId = design.id,
                                            fontFamily = design.defaultFontFamily,
                                        )
                                    },
                                    label = { Text(design.title) },
                                )
                            }
                        }
                    }
                }
            }
        } else if (activeType == WidgetType.WORLD_CLOCK) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    look = LiquidGlassLook.CRYSTAL,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                        Text("World Timezone", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "London" to "Europe/London",
                                "New York" to "America/New_York",
                                "Tokyo" to "Asia/Tokyo",
                                "Dubai" to "Asia/Dubai",
                                "New Delhi" to "Asia/Kolkata",
                            ).forEach { (city, zone) ->
                                FilterChip(
                                    selected = config.worldZoneId == zone,
                                    onClick = { config = config.copy(worldCityName = city, worldZoneId = zone) },
                                    label = { Text(city) },
                                )
                            }
                        }
                    }
                }
            }
        } else if (activeType == WidgetType.COUNTDOWN) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    look = LiquidGlassLook.CRYSTAL,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                        Text("Countdown Event", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = config.countdownTitle,
                            onValueChange = { config = config.copy(countdownTitle = it) },
                            label = { Text("Event Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(7, 14, 30, 90).forEach { days ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        config = config.copy(
                                            countdownTargetEpochMs = System.currentTimeMillis() + days * 86_400_000L,
                                        )
                                    },
                                    label = { Text("+$days days") },
                                )
                            }
                        }
                    }
                }
            }
        } else if (activeType == WidgetType.NOTES) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    look = LiquidGlassLook.CRYSTAL,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                        Text("Quick Note Content", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = config.notesText,
                            onValueChange = { config = config.copy(notesText = it) },
                            label = { Text("Note Text") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Open-Meteo Weather City Configurator (when WEATHER selected)
        if (activeType == WidgetType.WEATHER) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    look = LiquidGlassLook.CRYSTAL,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                        Text("Weather City (Open-Meteo)", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = cityInput,
                            onValueChange = { cityInput = it },
                            label = { Text("City Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    if (weatherRepository == null) return@launch
                                    val found = weatherRepository.searchCity(cityInput).getOrNull()?.firstOrNull()
                                    if (found != null) {
                                        config = config.copy(
                                            cityQuery = found.name,
                                            latitude = found.latitude,
                                            longitude = found.longitude,
                                        )
                                        weatherSnapshot = weatherRepository.getWeather(
                                            found.latitude,
                                            found.longitude,
                                            found.name,
                                            found.country,
                                            forceRefresh = true,
                                        )
                                        statusMsg = "Updated weather for ${found.name}, ${found.country}."
                                    } else {
                                        statusMsg = "City not found on Open-Meteo."
                                    }
                                }
                            },
                        ) { Text("Fetch Live Weather") }
                    }
                }
            }
        }

        // Save / Draft / Reset / Pin Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
            ) {
                OutlinedButton(
                    onClick = {
                        config = WidgetConfig(
                            appWidgetId = config.appWidgetId,
                            widgetType = config.widgetType,
                        )
                        statusMsg = "Restored defaults."
                    },
                ) { Text("Reset") }

                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            val draftId = "wdraft-${config.widgetType}-${System.currentTimeMillis() / 1000}"
                            studioProjectRepository?.saveProject(
                                id = draftId,
                                name = "${config.resolvedWidgetType().name.replace('_', ' ')} (${config.surfaceStyle.name})",
                                projectType = "WIDGET_DRAFT",
                                configJson = ConfigJson.encode(config),
                            )
                            statusMsg = "Saved widget draft."
                        }
                    },
                ) { Text("Save Draft") }

                if (onApplyConfiguredWidget != null) {
                    Button(
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        onClick = { onApplyConfiguredWidget(config) },
                    ) { Text("Apply") }
                } else {
                    Button(
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        onClick = {
                            scope.launch {
                                widgetRepository?.saveConfig(config)
                            }
                            pinCurrentWidget()
                        },
                    ) { Text("Add to Home") }
                }
            }
        }

        if (savedWidgetDrafts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Text("Saved Widget Drafts", style = MaterialTheme.typography.headlineSmall)
                    savedWidgetDrafts.forEach { entity ->
                        val draftCfg = remember(entity.id, entity.updatedAtEpochMs) {
                            runCatching { ConfigJson.decode<WidgetConfig>(entity.configJson) }.getOrNull()
                        }
                        if (draftCfg != null) {
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                look = draftCfg.stylePreset,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                                    Text(entity.name, style = MaterialTheme.typography.titleMedium)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                config = draftCfg
                                                statusMsg = "Loaded '${entity.name}' into editor."
                                            },
                                        ) { Text("Customize") }
                                        Button(
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            onClick = {
                                                config = draftCfg
                                                scope.launch { widgetRepository?.saveConfig(draftCfg) }
                                                pinCurrentWidget()
                                            },
                                        ) { Text("Apply") }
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
                }
            }
        }
    }
}


