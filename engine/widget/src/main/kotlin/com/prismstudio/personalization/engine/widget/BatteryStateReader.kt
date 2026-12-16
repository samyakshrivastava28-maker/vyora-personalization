package com.prismstudio.personalization.engine.widget

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.prismstudio.personalization.core.model.BatteryWidgetState

object BatteryStateReader {
    fun read(context: Context): BatteryWidgetState {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            100
        }
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val statusText = when {
            status == BatteryManager.BATTERY_STATUS_FULL -> "CHARGED"
            isCharging -> "CHARGING"
            else -> "VYORA GLASS"
        }
        return BatteryWidgetState(
            levelPercent = pct,
            isCharging = isCharging,
            statusText = statusText,
            deviceLabel = Build.MODEL ?: "Android",
        )
    }
}
