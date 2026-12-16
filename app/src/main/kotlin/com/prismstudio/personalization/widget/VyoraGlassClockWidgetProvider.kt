package com.prismstudio.personalization.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import com.prismstudio.personalization.MainActivity
import com.prismstudio.personalization.R

class VyoraGlassClockWidgetProvider : AppWidgetProvider() {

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
            val views = RemoteViews(context.packageName, R.layout.widget_vyora_glass_clock)
            views.setImageViewBitmap(R.id.widget_glass_bg, renderLiquidGlassSurface(900, 420))

            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        /**
         * Pre-renders a calibrated Liquid Glass Frost/Prism backdrop for RemoteViews.
         * Android AppWidgets cannot run continuous GLSL shaders, so rasterized glass surfaces
         * preserve crisp edge highlights, specular sheen, and chromatic rim accents.
         */
        fun renderLiquidGlassSurface(width: Int, height: Int): Bitmap {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val rect = RectF(4f, 4f, width - 4f, height - 4f)
            val radius = 56f

            // Deep obsidian translucent base
            val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(
                        Color.argb(218, 12, 18, 30),
                        Color.argb(200, 18, 26, 42),
                        Color.argb(222, 8, 12, 22),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(rect, radius, radius, basePaint)

            // Subtle cyan & violet internal caustic glow
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    width * 0.22f, height * 0.18f, width * 0.65f,
                    Color.argb(72, 103, 232, 249),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(rect, radius, radius, glowPaint)

            val violetGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    width * 0.85f, height * 0.88f, width * 0.55f,
                    Color.argb(66, 168, 85, 247),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(rect, radius, radius, violetGlow)

            // Top specular glass highlight
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, height * 0.45f,
                    Color.argb(46, 255, 255, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(rect, radius, radius, sheenPaint)

            // Chromatic prism rim border
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(
                        Color.argb(175, 103, 232, 249),
                        Color.argb(130, 255, 255, 255),
                        Color.argb(175, 168, 85, 247),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(rect, radius, radius, rimPaint)
            return bitmap
        }
    }
}
