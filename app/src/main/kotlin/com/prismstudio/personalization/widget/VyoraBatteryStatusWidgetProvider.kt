package com.prismstudio.personalization.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.prismstudio.personalization.R
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetType
import com.prismstudio.personalization.engine.widget.BatteryStateReader
import com.prismstudio.personalization.engine.widget.WidgetBitmapRenderer
import kotlinx.coroutines.launch

class VyoraBatteryStatusWidgetProvider : BaseVyoraWidgetProvider(WidgetType.BATTERY) {

    override fun defaultWidthDp(): Int = 110
    override fun defaultHeightDp(): Int = 110

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_POWER_CONNECTED ||
            intent.action == Intent.ACTION_POWER_DISCONNECTED ||
            intent.action == Intent.ACTION_BATTERY_LOW ||
            intent.action == Intent.ACTION_BATTERY_OKAY
        ) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VyoraBatteryStatusWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val pending = goAsync()
                scope.launch {
                    try {
                        for (id in ids) {
                            renderAndPush(context, manager, id, manager.getAppWidgetOptions(id))
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    override suspend fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        widthPx: Int,
        heightPx: Int,
    ): RemoteViews {
        val state = BatteryStateReader.read(context)
        val views = RemoteViews(context.packageName, R.layout.widget_vyora_image_only)
        val bmp = WidgetBitmapRenderer.render(
            config = config,
            widthPx = widthPx,
            heightPx = heightPx,
            includeDynamicContent = true,
            batteryState = state,
        )
        views.setImageViewBitmap(R.id.widget_rendered_image, bmp)
        views.setOnClickPendingIntent(R.id.widget_image_root, createConfigurePendingIntent(context, appWidgetId))
        return views
    }
}
