package com.prismstudio.personalization.core.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val CURRENT_SCHEMA_VERSION = 1

@Serializable
enum class QualityProfile {
    LOW,
    BALANCED,
    HIGH,
}

/**
 * Calibrated Liquid Glass looks ported from the charles-liquid-glass optical specification.
 */
@Serializable
enum class LiquidGlassLook {
    /** Middle third true; outer third bends toward center with chromatic dispersion rainbow rim. */
    PRISM,
    /** Heavy 9.6% center blur with a sharp bent rim. */
    DOME,
    /** Middle 62% true, 19% outer squeeze, 8% mirrored outermost rim for readable overlays. */
    CRYSTAL,
    /** Even 4.1% blur with zero bend; safe behind interactive UI controls and text. */
    FROST,
}

@Serializable
enum class WallpaperSourceType {
    CURATED_LOCAL,
    USER_IMPORTED,
    AI_GENERATED,
    LIVE_SCENE,
    DEPTH_COMPOSITION,
}

@Serializable
enum class SceneType {
    LIQUID_GLASS_ORBS,
    FLUID_RIBBONS,
    WAVE_FIELD,
    PARTICLE_NEBULA,
    FLUID_GRADIENT,
    DEPTH_PARALLAX,
}

@Serializable
enum class WidgetType {
    CLOCK_DIGITAL,
    CLOCK_ANALOG,
    BATTERY,
    CALENDAR,
    WEATHER,
    WORLD_CLOCK,
    COUNTDOWN,
    NOTES,
    ;

    companion object {
        fun fromRaw(raw: String?, fallback: WidgetType = CLOCK_DIGITAL): WidgetType {
            val normalized = raw?.trim()?.uppercase() ?: return fallback
            return when (normalized) {
                "CLOCK", "CLOCK_DIGITAL" -> CLOCK_DIGITAL
                "CLOCK_ANALOG", "ANALOG_CLOCK" -> CLOCK_ANALOG
                "BATTERY" -> BATTERY
                "CALENDAR" -> CALENDAR
                "WEATHER" -> WEATHER
                "CRYPTO_TICKER", "CRYPTO", "DAILY_QUOTE", "QUOTE" -> fallback
                "WORLD_CLOCK", "WORLD" -> WORLD_CLOCK
                "COUNTDOWN" -> COUNTDOWN
                "NOTES", "NOTE" -> NOTES
                else -> entries.firstOrNull { it.name == normalized } ?: fallback
            }
        }
    }
}

@Serializable
enum class WidgetSurfaceStyle {
    NORMAL,
    LIQUID_GLASS,
    GRADIENT,
    AMOLED,
    TRANSPARENT,
    SOLID,
}

@Serializable
enum class WidgetTextAlignment {
    START,
    CENTER,
    END,
}

@Serializable
enum class ClockMode {
    DIGITAL,
    ANALOG,
}

@Serializable
enum class ClockFormat {
    HOUR_12,
    HOUR_24,
}

@Serializable
data class ClockOverlayConfig(
    val enabled: Boolean = true,
    val clockStyle: String = "DIGITAL_BOLD",
    val is24Hour: Boolean = true,
    val showAmPm: Boolean = false,
    val showSeconds: Boolean = false,
    val showDate: Boolean = true,
    val dateFormat: String = "EEE, MMM d",
    val fontFamily: String = "SANS",
    val clockScale: Float = 1.0f,
    val clockColorHex: Long = 0xFFFFFFFF,
    val positionX: Float = 0.5f,
    val positionY: Float = 0.28f,
    val alignment: String = "CENTER",
    val glassOverlayLook: LiquidGlassLook = LiquidGlassLook.FROST,
)

@Serializable
data class GlassMaterialConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val look: LiquidGlassLook = LiquidGlassLook.FROST,
    val intensity: Float = 1.0f,
    val specularHighlight: Float = 0.65f,
    val chromaticAberration: Float = 0.35f,
)

@Serializable
data class ThemeConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val id: String,
    val name: String,
    val primaryColorHex: Long,
    val accentColorHex: Long,
    val surfaceColorHex: Long,
    val isAmoled: Boolean = true,
    val glassMaterial: GlassMaterialConfig = GlassMaterialConfig(),
    val iconPackPackage: String? = null,
)

@Serializable
data class WallpaperMetadata(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val id: String,
    val title: String,
    val category: String,
    val width: Int,
    val height: Int,
    val format: String,
    val fileSizeBytes: Long,
    val isAmoled: Boolean,
    val sourceType: WallpaperSourceType,
    val localUri: String,
    val isFavorite: Boolean = false,
)

@Serializable
data class SceneConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val id: String,
    val name: String,
    val sceneType: SceneType,
    val qualityProfile: QualityProfile = QualityProfile.BALANCED,
    val animationSpeed: Float = 1.0f,
    val touchEnabled: Boolean = true,
    val gyroEnabled: Boolean = true,
    val glassMaterial: GlassMaterialConfig = GlassMaterialConfig(look = LiquidGlassLook.PRISM),
    val primaryColorHex: Long = 0xFF67E8F9,
    val secondaryColorHex: Long = 0xFFA855F7,
    val backgroundColorHex: Long = 0xFF05070B,
    val glassIntensity: Float = 1.0f,
    val particleDensity: Float = 1.0f,
    val clockOverlay: ClockOverlayConfig = ClockOverlayConfig(),
    val depthConfig: DepthCompositionConfig? = null,
    val backgroundAssetPath: String = "",
)

@Serializable
data class WidgetConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appWidgetId: Int = 0,
    val widgetType: String = WidgetType.CLOCK_DIGITAL.name,
    val stylePreset: LiquidGlassLook = LiquidGlassLook.FROST,
    val primaryColorHex: Long = 0xFFFFFFFF,
    val backgroundColorHex: Long = 0xFF0A0D14,
    val typographyScale: Float = 1.0f,
    val dataSource: String = "SYSTEM_TIME",
    val updateIntervalMinutes: Int = 30,
    val glassMaterial: GlassMaterialConfig = GlassMaterialConfig(look = LiquidGlassLook.FROST),
    val clockMode: ClockMode = ClockMode.DIGITAL,
    val clockFormat: ClockFormat = ClockFormat.HOUR_24,
    val surfaceStyle: WidgetSurfaceStyle = WidgetSurfaceStyle.LIQUID_GLASS,
    val fontFamily: String = "SANS",
    val accentColorHex: Long = 0xFF67E8F9,
    val showDate: Boolean = true,
    val showSeconds: Boolean = false,
    val cornerRadiusDp: Float = 22f,
    val backdropOpacity: Float = 0.85f,
    val blurIntensity: Float = 0.65f,
    val paddingDp: Float = 16f,
    val elementSpacingDp: Float = 6f,
    val textAlignment: WidgetTextAlignment = WidgetTextAlignment.START,
    val fontWeight: Int = 700,
    val customLabel: String = "",
    val cityQuery: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val useCurrentLocation: Boolean = false,
    val tempUnit: String = "C",
    val calendarStyle: String = "MONTH_GRID",
    val clockDesignId: String = "DIGITAL_BOLD",
    val notesText: String = "Design with clarity.",
    val countdownTitle: String = "Launch Day",
    val countdownTargetEpochMs: Long = 0L,
    val worldZoneId: String = "Europe/London",
    val worldCityName: String = "London",
) {
    fun resolvedWidgetType(): WidgetType = WidgetType.fromRaw(widgetType)
}

@Serializable
data class DepthCompositionConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val id: String,
    val sourceImageUri: String,
    val foregroundMaskUri: String? = null,
    val backgroundUri: String? = null,
    val clockStyle: String = "MINIMAL_BOLD",
    val parallaxStrength: Float = 0.5f,
    val foregroundCutoutUri: String? = null,
    val clockConfig: ClockOverlayConfig = ClockOverlayConfig(),
    val segmentationBackend: String = "MLKIT_SUBJECT",
    val featherRadiusPx: Float = 4f,
)

@Serializable
data class WeatherSnapshot(
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val country: String = "",
    val temperatureC: Double,
    val apparentTempC: Double = 0.0,
    val humidityPct: Int = 0,
    val windSpeedKmh: Double = 0.0,
    val weatherCode: Int = 0,
    val isDay: Boolean = true,
    val dailyMinC: Double = 0.0,
    val dailyMaxC: Double = 0.0,
    val fetchedAtEpochMs: Long = 0L,
    val isStale: Boolean = false,
    val errorMessage: String? = null,
    val attribution: String = "Weather data by Open-Meteo.com",
)

@Serializable
data class BatteryWidgetState(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false,
    val statusText: String = "VYORA GLASS",
    val deviceLabel: String = "S24",
)

@Serializable
data class GeocodingLocation(
    val id: Long = 0L,
    val name: String,
    val country: String = "",
    val admin1: String? = null,
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
)

object ConfigJson {
    @OptIn(ExperimentalSerializationApi::class)
    val serializer: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        prettyPrint = false
    }

    inline fun <reified T> encode(value: T): String = serializer.encodeToString(value)

    inline fun <reified T> decode(raw: String): T = serializer.decodeFromString(raw)
}
