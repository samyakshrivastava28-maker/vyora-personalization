package com.prismstudio.personalization.engine.wallpaper

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import com.prismstudio.personalization.core.model.GlassObjectConfig
import com.prismstudio.personalization.core.model.MotionAxis
import com.prismstudio.personalization.core.model.MotionAxisBinding
import com.prismstudio.personalization.core.model.MotionTargetProperty
import kotlin.math.abs
import kotlin.math.PI

data class EvaluatedObjectTransform(
    val posX: Float,
    val posY: Float,
    val depthZ: Float,
    val rotationDeg: Float,
    val scale: Float,
)

/**
 * Gimbal-lock-safe orientation controller using TYPE_ROTATION_VECTOR (with accelerometer fallback),
 * display-rotation coordinate remapping, dead-zone filtering, smoothing, and zero calibration.
 */
class RotationVectorMotionController(
    context: Context? = null,
) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context?.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val isSensorAvailable: Boolean get() = rotationSensor != null

    @Volatile private var displayRotation: Int = Surface.ROTATION_0
    @Volatile private var rawX = 0f
    @Volatile private var rawY = 0f
    @Volatile private var rawZ = 0f

    @Volatile private var zeroX = 0f
    @Volatile private var zeroY = 0f
    @Volatile private var zeroZ = 0f
    @Volatile private var hasCalibrated = false

    @Volatile var smoothX = 0f
        private set
    @Volatile var smoothY = 0f
        private set
    @Volatile var smoothZ = 0f
        private set

    private val rotMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientation = FloatArray(3)
    private var registered = false

    fun setDisplayRotation(rotation: Int) {
        displayRotation = rotation
    }

    fun start() {
        if (registered || rotationSensor == null) return
        sensorManager?.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        registered = true
    }

    fun stop() {
        if (!registered) return
        sensorManager?.unregisterListener(this)
        registered = false
    }

    fun resetCalibration() {
        zeroX = rawX
        zeroY = rawY
        zeroZ = rawZ
        hasCalibrated = true
        smoothX = 0f
        smoothY = 0f
        smoothZ = 0f
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
            val (axisX, axisY) = when (displayRotation) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(rotMatrix, axisX, axisY, remappedMatrix)
            SensorManager.getOrientation(remappedMatrix, orientation)

            // Normalize radians (~ +-45 deg tilt -> +-1.0)
            val normScale = (PI / 4.0).toFloat()
            val nx = (orientation[2] / normScale).coerceIn(-1.5f, 1.5f) // roll (left/right)
            val ny = (orientation[1] / normScale).coerceIn(-1.5f, 1.5f) // pitch (forward/back)
            val nz = (orientation[0] / normScale).coerceIn(-1.5f, 1.5f) // azimuth (perpendicular Z)
            ingestNormalizedSample(nx, ny, nz)
        } else if (event.values.size >= 3) {
            val nx = (-event.values[0] / 9.81f).coerceIn(-1f, 1f)
            val ny = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
            val nz = (event.values[2] / 9.81f - 1f).coerceIn(-1f, 1f)
            ingestNormalizedSample(nx, ny, nz)
        }
    }

    fun ingestNormalizedSample(nx: Float, ny: Float, nz: Float, alpha: Float = 0.16f) {
        rawX = nx
        rawY = ny
        rawZ = nz
        if (!hasCalibrated) {
            zeroX = nx
            zeroY = ny
            zeroZ = nz
            hasCalibrated = true
        }
        val dx = (nx - zeroX).coerceIn(-1f, 1f)
        val dy = (ny - zeroY).coerceIn(-1f, 1f)
        val dz = wrapDelta(nz - zeroZ).coerceIn(-1f, 1f)

        smoothX += (dx - smoothX) * alpha
        smoothY += (dy - smoothY) * alpha
        smoothZ += (dz - smoothZ) * alpha
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private fun wrapDelta(delta: Float): Float {
            var d = delta
            while (d > 1f) d -= 2f
            while (d < -1f) d += 2f
            return d
        }

        fun applyBindingDelta(binding: MotionAxisBinding, axisValue: Float): Float {
            if (!binding.enabled) return 0f
            val dead = binding.deadZone.coerceIn(0f, 0.5f)
            val filtered = if (abs(axisValue) <= dead) 0f else axisValue
            val signed = if (binding.inverted) -filtered else filtered
            val scaled = (signed * binding.sensitivity).coerceIn(-1f, 1f)
            val mid = (binding.rangeMin + binding.rangeMax) * 0.5f
            val halfSpan = (binding.rangeMax - binding.rangeMin) * 0.5f
            return (mid + scaled * halfSpan).coerceIn(binding.rangeMin, binding.rangeMax)
        }

        fun evaluateObject(
            obj: GlassObjectConfig,
            axisX: Float,
            axisY: Float,
            axisZ: Float,
        ): EvaluatedObjectTransform {
            var posX = obj.posX
            var posY = obj.posY
            var depthZ = obj.depthZ
            var rot = obj.rotationDeg
            var scale = 1.0f

            for (binding in obj.motionBindings) {
                val input = when (binding.axis) {
                    MotionAxis.X -> axisX
                    MotionAxis.Y -> axisY
                    MotionAxis.Z -> axisZ
                }
                val delta = applyBindingDelta(binding, input)
                when (binding.target) {
                    MotionTargetProperty.OFFSET_X -> posX = (posX + delta).coerceIn(0.05f, 0.95f)
                    MotionTargetProperty.OFFSET_Y -> posY = (posY + delta).coerceIn(0.05f, 0.95f)
                    MotionTargetProperty.DEPTH_Z -> depthZ = (depthZ + delta).coerceIn(0.1f, 1.5f)
                    MotionTargetProperty.ROTATION_Z -> rot += delta
                    MotionTargetProperty.SCALE -> scale = (scale + delta).coerceIn(0.4f, 1.8f)
                }
            }
            return EvaluatedObjectTransform(posX, posY, depthZ, rot, scale)
        }
    }
}
