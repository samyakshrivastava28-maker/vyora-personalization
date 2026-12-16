package com.prismstudio.personalization.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallpapers")
data class WallpaperEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val width: Int,
    val height: Int,
    val format: String,
    val fileSizeBytes: Long,
    val isAmoled: Boolean,
    val sourceType: String,
    val localUri: String,
    val isFavorite: Boolean,
    val schemaVersion: Int,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "studio_projects")
data class StudioProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val projectType: String,
    val configJson: String,
    val thumbnailUri: String?,
    val schemaVersion: Int,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "theme_presets")
data class ThemePresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val configJson: String,
    val isActive: Boolean,
    val schemaVersion: Int,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "widget_instances")
data class WidgetInstanceEntity(
    @PrimaryKey val appWidgetId: Int,
    val widgetType: String,
    val configJson: String,
    val schemaVersion: Int,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "weather_cache")
data class WeatherCacheEntity(
    @PrimaryKey val locationKey: String,
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val country: String,
    val temperatureC: Double,
    val apparentTempC: Double,
    val humidityPct: Int,
    val windSpeedKmh: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val dailyMinC: Double,
    val dailyMaxC: Double,
    val fetchedAtEpochMs: Long,
    val attribution: String,
)
