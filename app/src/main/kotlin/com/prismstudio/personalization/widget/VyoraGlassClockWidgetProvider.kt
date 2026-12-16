package com.prismstudio.personalization.widget

import android.content.Context
import android.widget.RemoteViews
import com.prismstudio.personalization.R
import com.prismstudio.personalization.core.model.ClockFormat
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetType
import com.prismstudio.personalization.engine.widget.WidgetBitmapRenderer

class VyoraGlassClockWidgetProvider : BaseVyoraWidgetProvider(WidgetType.CLOCK_DIGITAL) {

    override suspend fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        widthPx: Int,
        heightPx: Int,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_vyora_glass_clock)
        val backdrop = WidgetBitmapRenderer.render(
            config = config,
            widthPx = widthPx,
            heightPx = heightPx,
            includeDynamicContent = false,
        )
        views.setImageViewBitmap(R.id.widget_glass_bg, backdrop)
        views.setTextColor(R.id.widget_clock_time, config.primaryColorHex.toInt())
        views.setTextColor(R.id.widget_clock_date, config.accentColorHex.toInt())

        if (config.clockFormat == ClockFormat.HOUR_12) {
            views.setCharSequence(R.id.widget_clock_time, "setFormat12Hour", "hh:mm")
            views.setCharSequence(R.id.widget_clock_time, "setFormat24Hour", "hh:mm")
        } else {
            views.setCharSequence(R.id.widget_clock_time, "setFormat12Hour", "HH:mm")
            views.setCharSequence(R.id.widget_clock_time, "setFormat24Hour", "HH:mm")
        }

        val label = config.customLabel.ifBlank { "VYORA • S WEB HUB" }
        views.setTextViewText(R.id.widget_brand_tag, label)
        views.setOnClickPendingIntent(R.id.widget_root, createConfigurePendingIntent(context, appWidgetId))
        return views
    }
}
