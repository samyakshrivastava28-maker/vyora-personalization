package com.prismstudio.personalization.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionModelsTest {

    @Test
    fun `new live composition starts with no optional glass objects`() {
        assertTrue(LiveCompositionConfig().objects.isEmpty())
    }

    @Test
    fun `live composition config round trip preserves explicitly added 3D objects and XYZ bindings`() {
        val original = LiveCompositionConfig(
            objects = listOf(
                GlassObjectConfig(id = "orb-1", shape = GlassShapeType.SPHERE),
                GlassObjectConfig(id = "prism-2", shape = GlassShapeType.PRISM),
            ),
        )
        val encoded = ConfigJson.encode(original)
        val decoded = ConfigJson.decode<LiveCompositionConfig>(encoded)
        assertEquals(original, decoded)
        assertEquals(2, decoded.objects.size)
        assertEquals(3, decoded.objects.first().motionBindings.size)
        assertEquals(setOf(MotionAxis.X, MotionAxis.Y, MotionAxis.Z), decoded.objects.first().motionBindings.map { it.axis }.toSet())
    }
}
