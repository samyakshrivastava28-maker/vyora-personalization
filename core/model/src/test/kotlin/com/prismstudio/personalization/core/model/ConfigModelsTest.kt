package com.prismstudio.personalization.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigModelsTest {

    @Test
    fun `theme config round trip preserves schema version and liquid glass look`() {
        val original = ThemeConfig(
            id = "obsidian-prism",
            name = "Obsidian Prism",
            primaryColorHex = 0xFF7DF9FF,
            accentColorHex = 0xFFA855F7,
            surfaceColorHex = 0xFF05070B,
            isAmoled = true,
            glassMaterial = GlassMaterialConfig(look = LiquidGlassLook.PRISM, intensity = 0.85f),
        )

        val json = ConfigJson.encode(original)
        val decoded = ConfigJson.decode<ThemeConfig>(json)

        assertEquals(CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(original, decoded)
    }

    @Test
    fun `unknown future fields are ignored safely during decoding`() {
        val raw = """
            {
              "schemaVersion": 2,
              "id": "scene-1",
              "name": "Orbital",
              "sceneType": "LIQUID_GLASS_ORBS",
              "futureExperimentalFlag": true
            }
        """.trimIndent()

        val decoded = ConfigJson.decode<SceneConfig>(raw)
        assertEquals("scene-1", decoded.id)
        assertEquals(SceneType.LIQUID_GLASS_ORBS, decoded.sceneType)
        assertTrue(decoded.touchEnabled)
    }
}
