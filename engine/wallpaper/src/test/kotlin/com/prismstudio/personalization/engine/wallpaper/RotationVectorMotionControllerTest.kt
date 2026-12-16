package com.prismstudio.personalization.engine.wallpaper

import com.prismstudio.personalization.core.model.GlassObjectConfig
import com.prismstudio.personalization.core.model.MotionAxis
import com.prismstudio.personalization.core.model.MotionAxisBinding
import com.prismstudio.personalization.core.model.MotionTargetProperty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RotationVectorMotionControllerTest {

    @Test
    fun `XYZ bindings move and rotate object independently and respect inversion`() {
        val obj = GlassObjectConfig(
            id = "test-orb",
            posX = 0.5f,
            posY = 0.5f,
            rotationDeg = 0f,
            motionBindings = listOf(
                MotionAxisBinding(axis = MotionAxis.X, target = MotionTargetProperty.OFFSET_X, rangeMin = -0.2f, rangeMax = 0.2f),
                MotionAxisBinding(axis = MotionAxis.Y, target = MotionTargetProperty.OFFSET_Y, inverted = true, rangeMin = -0.2f, rangeMax = 0.2f),
                MotionAxisBinding(axis = MotionAxis.Z, target = MotionTargetProperty.ROTATION_Z, rangeMin = -40f, rangeMax = 40f),
            ),
        )

        val result = RotationVectorMotionController.evaluateObject(obj, axisX = 1.0f, axisY = 1.0f, axisZ = 0.5f)
        assertEquals(0.7f, result.posX, 0.001f)
        assertEquals(0.3f, result.posY, 0.001f) // inverted Y
        assertEquals(20f, result.rotationDeg, 0.01f)
    }

    @Test
    fun `dead zone suppresses small jitter and calibration resets center`() {
        val binding = MotionAxisBinding(
            axis = MotionAxis.X,
            target = MotionTargetProperty.OFFSET_X,
            deadZone = 0.05f,
            rangeMin = -0.3f,
            rangeMax = 0.3f,
        )
        assertEquals(0f, RotationVectorMotionController.applyBindingDelta(binding, 0.03f), 0.0001f)
        assertTrue(RotationVectorMotionController.applyBindingDelta(binding, 0.5f) > 0.1f)

        val controller = RotationVectorMotionController(null)
        controller.ingestNormalizedSample(0.4f, -0.2f, 0.1f, alpha = 1.0f)
        controller.resetCalibration()
        assertEquals(0f, controller.smoothX, 0.0001f)
        assertEquals(0f, controller.smoothY, 0.0001f)
        assertEquals(0f, controller.smoothZ, 0.0001f)
    }
}
