package com.prismstudio.personalization.core.model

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
    PARTICLE_NEBULA,
    FLUID_GRADIENT,
    DEPTH_PARALLAX,
}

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
)

@Serializable
data class WidgetConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appWidgetId: Int,
    val widgetType: String,
    val stylePreset: LiquidGlassLook = LiquidGlassLook.FROST,
    val primaryColorHex: Long = 0xFFFFFFFF,
    val backgroundColorHex: Long = 0xFF0A0D14,
    val typographyScale: Float = 1.0f,
    val dataSource: String = "SYSTEM_TIME",
    val updateIntervalMinutes: Int = 30,
    val glassMaterial: GlassMaterialConfig = GlassMaterialConfig(look = LiquidGlassLook.FROST),
)

@Serializable
data class DepthCompositionConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val id: String,
    val sourceImageUri: String,
    val foregroundMaskUri: String? = null,
    val backgroundUri: String? = null,
    val clockStyle: String = "MINIMAL_BOLD",
    val parallaxStrength: Float = 0.5f,
)

object ConfigJson {
    val serializer: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    inline fun <reified T> encode(value: T): String = serializer.encodeToString(value)

    inline fun <reified T> decode(raw: String): T = serializer.decodeFromString(raw)
}
