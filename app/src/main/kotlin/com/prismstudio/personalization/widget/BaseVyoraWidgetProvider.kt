package com.prismstudio.personalization.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.prismstudio.personalization.PrismStudioApplication
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetType
import com.prismstudio.personalization.engine.widget.WidgetBitmapRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

abstract class BaseVyoraWidgetProvider(
    private val defaultType: WidgetType,
) : AppWidgetProvider() {

    protected val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        scope.launch {
            try {
                for (id in appWidgetIds) {
                    val options = appWidgetManager.getAppWidgetOptions(id)
                    renderAndPush(context, appWidgetManager, id, options)
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pending = goAsync()
        scope.launch {
            try {
                renderAndPush(context, appWidgetManager, appWidgetId, newOptions)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val app = context.applicationContext as? PrismStudioApplication ?: return
        val pending = goAsync()
        scope.launch {
            try {
                for (id in appWidgetIds) {
                    app.container.widgetInstanceRepository.deleteConfig(id)
                }
            } finally {
                pending.finish()
            }
        }
    }

    protected suspend fun renderAndPush(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        options: Bundle,
    ) {
        val app = context.applicationContext as? PrismStudioApplication ?: return
        val repo = app.container.widgetInstanceRepository
        val config = repo.loadConfig(appWidgetId, defaultType)
        val density = context.resources.displayMetrics.density
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, defaultWidthDp())
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, defaultHeightDp())
        val (wPx, hPx) = WidgetBitmapRenderer.computeTargetSizePx(maxW, maxH, density)

        val views = buildRemoteViews(context, appWidgetId, config, wPx, hPx)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    protected fun createConfigurePendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, WidgetConfigureActivity::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    protected open fun defaultWidthDp(): Int = 250
    protected open fun defaultHeightDp(): Int = 110

    protected abstract suspend fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        widthPx: Int,
        heightPx: Int,
    ): RemoteViews
}
