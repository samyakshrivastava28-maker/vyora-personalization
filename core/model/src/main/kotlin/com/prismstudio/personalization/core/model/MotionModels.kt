package com.prismstudio.personalization.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class GlassShapeType {
    SPHERE,
    BUBBLE,
    RING_TORUS,
    CAPSULE,
    CUBE,
    PRISM,
    CRYSTAL,
    LIQUID_BLOB,
    CURVED_PANEL,
}

@Serializable
enum class MotionAxis {
    X,
    Y,
    Z,
}

@Serializable
enum class MotionTargetProperty {
    OFFSET_X,
    OFFSET_Y,
    DEPTH_Z,
    ROTATION_Z,
    SCALE,
}

@Serializable
enum class MotionProfile(val smoothing: Float, val defaultSensitivity: Float, val deadZone: Float) {
    SUBTLE(smoothing = 0.08f, defaultSensitivity = 0.45f, deadZone = 0.04f),
    SMOOTH(smoothing = 0.14f, defaultSensitivity = 0.85f, deadZone = 0.03f),
    RESPONSIVE(smoothing = 0.28f, defaultSensitivity = 1.25f, deadZone = 0.015f),
    DYNAMIC(smoothing = 0.40f, defaultSensitivity = 1.65f, deadZone = 0.01f),
    CUSTOM(smoothing = 0.18f, defaultSensitivity = 1.0f, deadZone = 0.02f),
}

@Serializable
data class MotionAxisBinding(
    val axis: MotionAxis,
    val enabled: Boolean = true,
    val target: MotionTargetProperty,
    val inverted: Boolean = false,
    val sensitivity: Float = 1.0f,
    val rangeMin: Float = -0.35f,
    val rangeMax: Float = 0.35f,
    val smoothing: Float = 0.16f,
    val deadZone: Float = 0.02f,
    val returnToCenter: Boolean = true,
)

@Serializable
data class GlassObjectConfig(
    val id: String,
    val shape: GlassShapeType = GlassShapeType.SPHERE,
    val widthScale: Float = 1.0f,
    val heightScale: Float = 1.0f,
    val posX: Float = 0.5f,
    val posY: Float = 0.52f,
    val depthZ: Float = 0.5f,
    val rotationDeg: Float = 0f,
    val transparency: Float = 0.85f,
    val refractionIntensity: Float = 0.85f,
    val frostBlur: Float = 0.20f,
    val reflectionIntensity: Float = 0.75f,
    val specularHighlight: Float = 0.80f,
    val chromaticDispersion: Float = 0.85f,
    val edgeThickness: Float = 1.0f,
    val tintColorHex: Long = 0xFF67E8F9,
    val secondaryColorHex: Long = 0xFFA855F7,
    val glowIntensity: Float = 0.55f,
    val distortion: Float = 0.25f,
    val animationSpeed: Float = 1.0f,
    val visible: Boolean = true,
    val motionProfile: MotionProfile = MotionProfile.SMOOTH,
    val motionBindings: List<MotionAxisBinding> = defaultBindings(),
) {
    companion object {
        fun defaultBindings(): List<MotionAxisBinding> = listOf(
            MotionAxisBinding(axis = MotionAxis.X, target = MotionTargetProperty.OFFSET_X, rangeMin = -0.25f, rangeMax = 0.25f),
            MotionAxisBinding(axis = MotionAxis.Y, target = MotionTargetProperty.OFFSET_Y, rangeMin = -0.25f, rangeMax = 0.25f),
            MotionAxisBinding(axis = MotionAxis.Z, target = MotionTargetProperty.ROTATION_Z, rangeMin = -35f, rangeMax = 35f),
        )
    }
}

@Serializable
data class LiveCompositionConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val scene: SceneConfig = SceneConfig(
        id = "vyora-default-live",
        name = "Liquid Prism Studio",
        sceneType = SceneType.LIQUID_GLASS_ORBS,
    ),
    val objects: List<GlassObjectConfig> = listOf(
        GlassObjectConfig(id = "orb-1", shape = GlassShapeType.SPHERE, posX = 0.38f, posY = 0.44f),
        GlassObjectConfig(
            id = "prism-2",
            shape = GlassShapeType.PRISM,
            posX = 0.66f,
            posY = 0.62f,
            widthScale = 0.85f,
            heightScale = 0.85f,
            tintColorHex = 0xFFFACC15,
        ),
    ),
)
