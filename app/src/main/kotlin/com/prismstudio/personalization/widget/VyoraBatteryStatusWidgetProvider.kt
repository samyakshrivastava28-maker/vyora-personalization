package com.prismstudio.personalization.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.BatteryManager
import android.widget.RemoteViews
import com.prismstudio.personalization.MainActivity
import com.prismstudio.personalization.R

class VyoraBatteryStatusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = ((level * 100f) / scale.coerceAtLeast(1)).toInt().coerceIn(0, 100)
            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            val views = RemoteViews(context.packageName, R.layout.widget_vyora_battery)
            views.setImageViewBitmap(R.id.battery_glass_bg, renderBatteryRingGlass(420, 420, pct))
            views.setTextViewText(R.id.battery_percent_text, "$pct%")
            views.setTextViewText(R.id.battery_status_text, if (isCharging) "CHARGING" else "VYORA GLASS")

            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId + 1000,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.battery_widget_root, pendingIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun renderBatteryRingGlass(width: Int, height: Int, pct: Int): Bitmap {
            val bmp = VyoraGlassClockWidgetProvider.renderLiquidGlassSurface(width, height)
            val canvas = Canvas(bmp)

            val pad = 34f
            val arcRect = RectF(pad, pad, width - pad, height - pad)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 18f
                color = Color.argb(45, 255, 255, 255)
            }
            canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)

            val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 18f
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(Color.rgb(250, 204, 21), Color.rgb(103, 232, 249)),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawArc(arcRect, -90f, 360f * (pct / 100f), false, progressPaint)
            return bmp
        }
    }
}
