package com.prismstudio.personalization.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.prismstudio.personalization.PrismStudioApplication
import com.prismstudio.personalization.R
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetType
import com.prismstudio.personalization.engine.widget.WidgetBitmapRenderer
import java.util.concurrent.TimeUnit

class VyoraWeatherWidgetProvider : BaseVyoraWidgetProvider(WidgetType.WEATHER) {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WeatherSyncWorker.schedule(context)
    }

    override suspend fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        widthPx: Int,
        heightPx: Int,
    ): RemoteViews {
        val app = context.applicationContext as? PrismStudioApplication
        val lat = config.latitude ?: 28.6139
        val lon = config.longitude ?: 77.2090
        val city = config.cityQuery.ifBlank { "New Delhi" }
        val snapshot = app?.container?.weatherRepository?.getWeather(
            latitude = lat,
            longitude = lon,
            cityName = city,
            forceRefresh = false,
        )

        val views = RemoteViews(context.packageName, R.layout.widget_vyora_image_only)
        val bmp = WidgetBitmapRenderer.render(
            config = config,
            widthPx = widthPx,
            heightPx = heightPx,
            includeDynamicContent = true,
            weather = snapshot,
        )
        views.setImageViewBitmap(R.id.widget_rendered_image, bmp)
        views.setOnClickPendingIntent(R.id.widget_image_root, createConfigurePendingIntent(context, appWidgetId))
        return views
    }
}

class WeatherSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val manager = AppWidgetManager.getInstance(applicationContext)
        val ids = manager.getAppWidgetIds(ComponentName(applicationContext, VyoraWeatherWidgetProvider::class.java))
        if (ids.isEmpty()) return Result.success()

        val app = applicationContext as? PrismStudioApplication ?: return Result.success()
        for (id in ids) {
            val config = app.container.widgetInstanceRepository.loadConfig(id, WidgetType.WEATHER)
            val lat = config.latitude ?: 28.6139
            val lon = config.longitude ?: 77.2090
            val city = config.cityQuery.ifBlank { "New Delhi" }
            val weather = app.container.weatherRepository.getWeather(lat, lon, city, forceRefresh = true)
            val options = manager.getAppWidgetOptions(id)
            val density = applicationContext.resources.displayMetrics.density
            val (wPx, hPx) = WidgetBitmapRenderer.computeTargetSizePx(
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 250),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110),
                density,
            )
            val bmp = WidgetBitmapRenderer.render(config, wPx, hPx, includeDynamicContent = true, weather = weather)
            val views = RemoteViews(applicationContext.packageName, R.layout.widget_vyora_image_only)
            views.setImageViewBitmap(R.id.widget_rendered_image, bmp)
            manager.updateAppWidget(id, views)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "vyora_weather_widget_sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WeatherSyncWorker>(30, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
