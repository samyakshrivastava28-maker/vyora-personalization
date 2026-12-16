package com.prismstudio.personalization.widget

import android.content.Context
import android.widget.RemoteViews
import com.prismstudio.personalization.R
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetType
import com.prismstudio.personalization.engine.widget.WidgetBitmapRenderer

class VyoraAnalogClockWidgetProvider : BaseVyoraWidgetProvider(WidgetType.CLOCK_ANALOG) {
    override fun defaultWidthDp(): Int = 140
    override fun defaultHeightDp(): Int = 140

    override suspend fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        widthPx: Int,
        heightPx: Int,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_vyora_image_only)
        val bmp = WidgetBitmapRenderer.render(config, widthPx, heightPx, includeDynamicContent = true)
        views.setImageViewBitmap(R.id.widget_rendered_image, bmp)
        views.setOnClickPendingIntent(R.id.widget_image_root, createConfigurePendingIntent(context, appWidgetId))
        return views
    }
}
