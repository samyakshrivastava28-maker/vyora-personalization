package com.prismstudio.personalization.core.data

import com.prismstudio.personalization.core.database.WidgetInstanceDao
import com.prismstudio.personalization.core.database.WidgetInstanceEntity
import com.prismstudio.personalization.core.model.CURRENT_SCHEMA_VERSION
import com.prismstudio.personalization.core.model.ClockMode
import com.prismstudio.personalization.core.model.ConfigJson
import com.prismstudio.personalization.core.model.LiquidGlassLook
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WidgetInstanceRepository(
    private val dao: WidgetInstanceDao,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    fun observeAll(): Flow<List<WidgetConfig>> = dao.observeAll().map { entities ->
        entities.map { entity -> decodeEntity(entity) }
    }

    fun observeConfig(
        appWidgetId: Int,
        defaultType: WidgetType = WidgetType.CLOCK_DIGITAL,
    ): Flow<WidgetConfig> = dao.observeByWidgetId(appWidgetId).map { entity ->
        if (entity == null) {
            defaultConfig(appWidgetId, defaultType)
        } else {
            decodeEntity(entity, defaultType)
        }
    }

    suspend fun loadConfig(
        appWidgetId: Int,
        defaultType: WidgetType = WidgetType.CLOCK_DIGITAL,
    ): WidgetConfig {
        val entity = dao.getByWidgetId(appWidgetId) ?: return defaultConfig(appWidgetId, defaultType)
        return decodeEntity(entity, defaultType)
    }

    suspend fun saveConfig(config: WidgetConfig) {
        val resolvedType = config.resolvedWidgetType()
        val normalized = config.copy(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            widgetType = resolvedType.name,
        )
        dao.upsert(
            WidgetInstanceEntity(
                appWidgetId = normalized.appWidgetId,
                widgetType = normalized.widgetType,
                configJson = ConfigJson.encode(normalized),
                schemaVersion = CURRENT_SCHEMA_VERSION,
                updatedAtEpochMs = nowMs(),
            ),
        )
    }

    suspend fun deleteConfig(appWidgetId: Int) {
        dao.deleteByWidgetId(appWidgetId)
    }

    suspend fun remapWidgetId(oldId: Int, newId: Int) {
        if (oldId == newId) return
        val existing = dao.getByWidgetId(oldId) ?: return
        val decoded = decodeEntity(existing).copy(appWidgetId = newId)
        saveConfig(decoded)
        dao.deleteByWidgetId(oldId)
    }

    fun defaultConfig(appWidgetId: Int, defaultType: WidgetType): WidgetConfig {
        return when (defaultType) {
            WidgetType.CLOCK_DIGITAL -> WidgetConfig(
                appWidgetId = appWidgetId,
                widgetType = WidgetType.CLOCK_DIGITAL.name,
                clockMode = ClockMode.DIGITAL,
                stylePreset = LiquidGlassLook.FROST,
                dataSource = "SYSTEM_TIME",
            )
            WidgetType.CLOCK_ANALOG -> WidgetConfig(
                appWidgetId = appWidgetId,
                widgetType = WidgetType.CLOCK_ANALOG.name,
                clockMode = ClockMode.ANALOG,
                stylePreset = LiquidGlassLook.CRYSTAL,
                dataSource = "SYSTEM_TIME",
            )
            WidgetType.BATTERY -> WidgetConfig(
                appWidgetId = appWidgetId,
                widgetType = WidgetType.BATTERY.name,
                stylePreset = LiquidGlassLook.PRISM,
                dataSource = "BATTERY_MANAGER",
            )
            WidgetType.CALENDAR -> WidgetConfig(
                appWidgetId = appWidgetId,
                widgetType = WidgetType.CALENDAR.name,
                stylePreset = LiquidGlassLook.FROST,
                dataSource = "SYSTEM_CALENDAR",
            )
            WidgetType.WEATHER -> WidgetConfig(
                appWidgetId = appWidgetId,
                widgetType = WidgetType.WEATHER.name,
                stylePreset = LiquidGlassLook.FROST,
                dataSource = "OPEN_METEO",
                updateIntervalMinutes = 30,
            )
            WidgetType.WORLD_CLOCK -> WidgetConfig(
                appWidgetId = appWidgetId,
                widgetType = WidgetType.WORLD_CLOCK.name,
                stylePreset = LiquidGlassLook.CRYSTAL,
                dataSource = "WORLD_CLOCK",
                worldCityName = "London",
                worldZoneId = "Europe/London",
            )
            WidgetType.COUNTDOWN -> WidgetConfig(
                appWidgetId = appWidgetId,
                widgetType = WidgetType.COUNTDOWN.name,
                stylePreset = LiquidGlassLook.PRISM,
                dataSource = "COUNTDOWN",
            )
            WidgetType.NOTES -> WidgetConfig(
                appWidgetId = appWidgetId,
                widgetType = WidgetType.NOTES.name,
                stylePreset = LiquidGlassLook.FROST,
                dataSource = "USER_NOTES",
            )
        }
    }

    private fun decodeEntity(
        entity: WidgetInstanceEntity,
        fallbackType: WidgetType = WidgetType.CLOCK_DIGITAL,
    ): WidgetConfig {
        val resolvedFallback = WidgetType.fromRaw(entity.widgetType, fallbackType)
        return runCatching {
            ConfigJson.decode<WidgetConfig>(entity.configJson).copy(
                appWidgetId = entity.appWidgetId,
            )
        }.getOrElse {
            defaultConfig(entity.appWidgetId, resolvedFallback)
        }
    }
}

