package com.prismstudio.personalization.feature.wallpapers

import com.prismstudio.personalization.core.model.ClockOverlayConfig
import com.prismstudio.personalization.core.model.ConfigJson
import com.prismstudio.personalization.core.model.GlassObjectConfig
import com.prismstudio.personalization.core.model.GlassShapeType
import com.prismstudio.personalization.core.model.LiveCompositionConfig
import com.prismstudio.personalization.core.model.SceneConfig
import com.prismstudio.personalization.core.model.SceneType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiquidGlassWallpaperEngineTest {

    @Test
    fun `catalogue contains only AI-generated image assets with unique metadata`() {
        val presets = LiquidGlassWallpaperEngine.presets
        assertTrue("Expected >= 7 AI image presets, got ${presets.size}", presets.size >= 7)
        assertTrue("All active presets must reference real image assets", presets.all { it.backgroundAssetPath.isNotBlank() })
        assertEquals(presets.size, presets.map { it.id }.toSet().size)
        assertEquals(presets.size, presets.map { it.title }.toSet().size)
        assertTrue(presets.map { it.category }.toSet().size >= 4)
    }

    @Test
    fun `default renderWallpaper does not bake optical glass tile`() {
        val preset = LiquidGlassWallpaperEngine.presets.first()
        val defaultBmp = LiquidGlassWallpaperEngine.renderWallpaper(preset, width = 180, height = 390)
        val explicitClean = LiquidGlassWallpaperEngine.renderWallpaper(
            preset = preset,
            width = 180,
            height = 390,
            includeRefractedGlassTile = false,
        )
        val withTile = LiquidGlassWallpaperEngine.renderWallpaper(
            preset = preset,
            width = 180,
            height = 390,
            includeRefractedGlassTile = true,
        )

        val defaultPixels = IntArray(180 * 390).also { defaultBmp.getPixels(it, 0, 180, 0, 0, 180, 390) }
        val cleanPixels = IntArray(180 * 390).also { explicitClean.getPixels(it, 0, 180, 0, 0, 180, 390) }
        val tilePixels = IntArray(180 * 390).also { withTile.getPixels(it, 0, 180, 0, 0, 180, 390) }

        assertTrue("Default render must match clean render with no glass tile", defaultPixels.contentEquals(cleanPixels))
        assertFalse("Forced glass tile alters pixels; default must not", defaultPixels.contentEquals(tilePixels))
    }

    @Test
    fun `clean composition defaults to zero objects and removing all objects persists cleanly`() {
        val context = RuntimeEnvironment.getApplication()
        val preset = LiquidGlassWallpaperEngine.presets.first()
        val defaultComp = LiveCompositionConfig(
            scene = SceneConfig(
                id = "scene-${preset.id}",
                name = preset.title,
                sceneType = SceneType.FLUID_GRADIENT,
                clockOverlay = ClockOverlayConfig(enabled = false),
            ),
        )
        assertTrue("Default LiveCompositionConfig must have zero glass objects", defaultComp.objects.isEmpty())

        val withTwoObjects = defaultComp.copy(
            objects = listOf(
                GlassObjectConfig(id = "g1", label = "Sphere 1", shape = GlassShapeType.SPHERE, posX = 0.35f, posY = 0.45f),
                GlassObjectConfig(id = "g2", label = "Prism 2", shape = GlassShapeType.PRISM, posX = 0.65f, posY = 0.60f),
            ),
        )
        val afterRemovingFirst = withTwoObjects.copy(objects = withTwoObjects.objects.filterNot { it.id == "g1" })
        assertEquals(listOf("g2"), afterRemovingFirst.objects.map { it.id })
        assertEquals(GlassShapeType.PRISM, afterRemovingFirst.objects.single().shape)

        val afterRemovingAll = afterRemovingFirst.copy(objects = emptyList())
        val decoded = ConfigJson.decode<LiveCompositionConfig>(ConfigJson.encode(afterRemovingAll))
        assertTrue("Removing all objects must survive serialization", decoded.objects.isEmpty())

        val cleanOut = LiquidGlassWallpaperEngine.renderCompositionBitmap(context, preset, decoded, 180, 390)
        assertEquals(180, cleanOut.width)
        assertEquals(390, cleanOut.height)
    }
}
