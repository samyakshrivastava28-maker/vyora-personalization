package com.prismstudio.personalization.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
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
import com.prismstudio.personalization.core.designsystem.VyoraSurfaceStyle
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
        } else if ((type == WidgetType.CRYPTO_TICKER || type == WidgetType.DAILY_QUOTE) && publicFeedClient != null) {
            publicFeeds = publicFeedClient.getFeeds()
        }
    }

    val previewBitmap = remember(config, batteryState, weatherSnapshot, publicFeeds) {
        val isSquare = config.resolvedWidgetType() == WidgetType.BATTERY ||
            config.resolvedWidgetType() == WidgetType.CLOCK_ANALOG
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

    fun providerClassFor(type: WidgetType): String = when (type) {
        WidgetType.CLOCK_DIGITAL, WidgetType.CRYPTO_TICKER, WidgetType.DAILY_QUOTE ->
            "com.prismstudio.personalization.widget.VyoraGlassClockWidgetProvider"
        WidgetType.CLOCK_ANALOG -> "com.prismstudio.personalization.widget.VyoraAnalogClockWidgetProvider"
        WidgetType.BATTERY -> "com.prismstudio.personalization.widget.VyoraBatteryStatusWidgetProvider"
        WidgetType.CALENDAR -> "com.prismstudio.personalization.widget.VyoraCalendarWidgetProvider"
        WidgetType.WEATHER -> "com.prismstudio.personalization.widget.VyoraWeatherWidgetProvider"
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
        contentPadding = PaddingValues(StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                Text("Widget Studio", style = MaterialTheme.typography.displaySmall)
                Text(
                    "True-output preview rendered by the exact home-screen bitmap engine.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                statusMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = StudioColors.SolarGold)
                }
            }
        }

        // True-Output Widget Preview
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF04060B), Color(0xFF102A3F), Color(0xFF281242)),
                        ),
                    )
                    .padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Widget Live Output Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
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
                            FilterChip(
                                selected = config.resolvedWidgetType() == type,
                                onClick = {
                                    config = config.copy(
                                        widgetType = type.name,
                                        clockMode = if (type == WidgetType.CLOCK_ANALOG) ClockMode.ANALOG else ClockMode.DIGITAL,
                                    )
                                },
                                label = { Text(type.name.replace('_', ' ')) },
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

        // Open-Meteo Weather City Configurator (when WEATHER selected)
        if (config.resolvedWidgetType() == WidgetType.WEATHER) {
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
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SolarGold, contentColor = Color.Black),
                        onClick = { onApplyConfiguredWidget(config) },
                    ) { Text("Apply", color = Color.Black) }
                } else {
                    Button(
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SolarGold, contentColor = Color.Black),
                        onClick = {
                            scope.launch {
                                widgetRepository?.saveConfig(config)
                            }
                            pinCurrentWidget()
                        },
                    ) { Text("Add to Home", color = Color.Black) }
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
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SolarGold, contentColor = Color.Black),
                                            onClick = {
                                                config = draftCfg
                                                scope.launch { widgetRepository?.saveConfig(draftCfg) }
                                                pinCurrentWidget()
                                            },
                                        ) { Text("Apply", color = Color.Black) }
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
