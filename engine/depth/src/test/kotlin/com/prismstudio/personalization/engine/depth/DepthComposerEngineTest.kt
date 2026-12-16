package com.prismstudio.personalization.engine.depth

import android.graphics.Bitmap
import android.graphics.Color
import com.prismstudio.personalization.core.model.ClockOverlayConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DepthComposerEngineTest {

    @Test
    fun `3-layer composition and manual mask brush edit modify foreground alpha cleanly`() {
        val source = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(20, 40, 80))
        }
        val mask = DepthComposerEngine.createFallbackCenterMask(200, 300)

        // Erase center spot on mask
        val editedMask = DepthComposerEngine.applyMaskBrush(
            mask = mask,
            normalizedX = 0.5f,
            normalizedY = 0.6f,
            radiusPx = 20f,
            erase = true,
        )
        assertEquals(0, Color.alpha(editedMask.getPixel(100, 180)))

        // Restore center spot on mask
        val restoredMask = DepthComposerEngine.applyMaskBrush(
            mask = editedMask,
            normalizedX = 0.5f,
            normalizedY = 0.6f,
            radiusPx = 20f,
            erase = false,
        )
        assertTrue(Color.alpha(restoredMask.getPixel(100, 180)) > 200)

        val composed = DepthComposerEngine.composeDepthLayers(
            source = source,
            mask = restoredMask,
            clock = ClockOverlayConfig(enabled = true),
            parallaxX = 0.3f,
            parallaxY = -0.2f,
        )
        assertEquals(200, composed.width)
        assertEquals(300, composed.height)
        source.recycle()
        restoredMask.recycle()
        composed.recycle()
    }
}
