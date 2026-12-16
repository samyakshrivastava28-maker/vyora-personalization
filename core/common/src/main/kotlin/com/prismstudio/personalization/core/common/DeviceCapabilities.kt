package com.prismstudio.personalization.core.common

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import com.prismstudio.personalization.core.model.QualityProfile

data class DeviceCapabilities(
    val manufacturer: String,
    val model: String,
    val sdkInt: Int,
    val totalRamMb: Long,
    val glesVersionMajor: Int,
    val hasGyroscope: Boolean,
    val supportsRenderEffect: Boolean,
    val supportsRuntimeShader: Boolean,
    val supportsLockScreenWallpaper: Boolean,
) {
    val recommendedQualityProfile: QualityProfile
        get() = recommendQualityProfile(sdkInt, totalRamMb, glesVersionMajor)

    companion object {
        fun recommendQualityProfile(
            sdkInt: Int,
            totalRamMb: Long,
            glesVersionMajor: Int,
        ): QualityProfile = when {
            glesVersionMajor < 3 || totalRamMb < 3500 -> QualityProfile.LOW
            sdkInt >= Build.VERSION_CODES.TIRAMISU && totalRamMb >= 6000 -> QualityProfile.HIGH
            else -> QualityProfile.BALANCED
        }

        fun inspect(context: Context): DeviceCapabilities {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            activityManager?.getMemoryInfo(memInfo)
            val totalRamMb = memInfo.totalMem / (1024L * 1024L)

            val configInfo = activityManager?.deviceConfigurationInfo
            val glesMajor = if (configInfo != null) {
                (configInfo.reqGlEsVersion and 0xFFFF0000.toInt()) shr 16
            } else {
                2
            }

            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val hasGyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null ||
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_GYROSCOPE)

            val sdk = Build.VERSION.SDK_INT
            return DeviceCapabilities(
                manufacturer = Build.MANUFACTURER,
                model = Build.MODEL,
                sdkInt = sdk,
                totalRamMb = totalRamMb,
                glesVersionMajor = glesMajor,
                hasGyroscope = hasGyro,
                supportsRenderEffect = sdk >= Build.VERSION_CODES.S,
                supportsRuntimeShader = sdk >= Build.VERSION_CODES.TIRAMISU,
                supportsLockScreenWallpaper = sdk >= Build.VERSION_CODES.N,
            )
        }
    }
}
