package com.prismstudio.personalization.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.prismstudio.personalization.PrismStudioApplication
import com.prismstudio.personalization.core.designsystem.StudioColors
import com.prismstudio.personalization.core.designsystem.StudioTheme
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetType
import com.prismstudio.personalization.feature.widgets.WidgetsScreen
import kotlinx.coroutines.launch

class WidgetConfigureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = application as PrismStudioApplication
        val repo = app.container.widgetInstanceRepository
        val weatherRepo = app.container.weatherRepository
        val providerInfo = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)
        val defaultType = when {
            providerInfo?.provider?.className?.contains("Analog") == true -> WidgetType.CLOCK_ANALOG
            providerInfo?.provider?.className?.contains("Battery") == true -> WidgetType.BATTERY
            providerInfo?.provider?.className?.contains("Calendar") == true -> WidgetType.CALENDAR
            providerInfo?.provider?.className?.contains("Weather") == true -> WidgetType.WEATHER
            providerInfo?.provider?.className?.contains("WorldClock") == true -> WidgetType.WORLD_CLOCK
            providerInfo?.provider?.className?.contains("Countdown") == true -> WidgetType.COUNTDOWN
            providerInfo?.provider?.className?.contains("Notes") == true -> WidgetType.NOTES
            else -> WidgetType.CLOCK_DIGITAL
        }

        setContent {
            val scope = rememberCoroutineScope()
            val initialConfig by produceState<WidgetConfig?>(initialValue = null, appWidgetId) {
                value = repo.loadConfig(appWidgetId, defaultType)
            }

            StudioTheme(amoledMode = true) {
                Scaffold(containerColor = StudioColors.AmoledBlack) { padding ->
                    initialConfig?.let { loaded ->
                        WidgetsScreen(
                            initialConfig = loaded,
                            weatherRepository = weatherRepo,
                            widgetRepository = repo,
                            onApplyConfiguredWidget = { updated ->
                                scope.launch {
                                    repo.saveConfig(updated.copy(appWidgetId = appWidgetId))
                                    val mgr = AppWidgetManager.getInstance(this@WidgetConfigureActivity)
                                    val updateIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId))
                                    }
                                    sendBroadcast(updateIntent)
                                    val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                    setResult(RESULT_OK, resultValue)
                                    finish()
                                }
                            },
                            modifier = Modifier.padding(padding),
                        )
                    }
                }
            }
        }
    }
}
