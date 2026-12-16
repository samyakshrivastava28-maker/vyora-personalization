package com.prismstudio.personalization.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionModelsTest {

    @Test
    fun `live composition config round trip preserves 3D objects and XYZ bindings`() {
        val original = LiveCompositionConfig()
        val encoded = ConfigJson.encode(original)
        val decoded = ConfigJson.decode<LiveCompositionConfig>(encoded)
        assertEquals(original, decoded)
        assertEquals(2, decoded.objects.size)
        assertEquals(3, decoded.objects.first().motionBindings.size)
    }
}
