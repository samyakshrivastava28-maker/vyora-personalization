package com.prismstudio.personalization.engine.widget

import com.prismstudio.personalization.core.model.BatteryWidgetState
import com.prismstudio.personalization.core.model.WeatherSnapshot
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetSurfaceStyle
import com.prismstudio.personalization.core.model.WidgetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetBitmapRendererTest {

    @Test
    fun `computeTargetSizePx clamps within RemoteViews binder safe bounds`() {
        val (w, h) = WidgetBitmapRenderer.computeTargetSizePx(widthDp = 800, heightDp = 600, density = 3.0f)
        assertTrue(w <= 960)
        assertTrue(h <= 960)
        assertTrue(w >= 220 && h >= 220)
    }

    @Test
    fun `render produces identical dimensions for preview and provider across all surface styles`() {
        WidgetSurfaceStyle.entries.forEach { style ->
            val cfg = WidgetConfig(
                appWidgetId = 42,
                widgetType = WidgetType.CLOCK_DIGITAL.name,
                surfaceStyle = style,
            )
            val preview = WidgetBitmapRenderer.render(cfg, 600, 300, includeDynamicContent = true)
            val backdrop = WidgetBitmapRenderer.render(cfg, 600, 300, includeDynamicContent = false)
            assertEquals(600, preview.width)
            assertEquals(300, preview.height)
            assertEquals(preview.width, backdrop.width)
            assertEquals(preview.height, backdrop.height)
            preview.recycle()
            backdrop.recycle()
        }
    }

    @Test
    fun `analog battery calendar and weather widgets render non-empty bitmaps`() {
        val battery = BatteryWidgetState(levelPercent = 73, isCharging = true, statusText = "CHARGING")
        val weather = WeatherSnapshot(
            latitude = 28.61,
            longitude = 77.20,
            cityName = "New Delhi",
            temperatureC = 32.0,
            apparentTempC = 34.0,
            humidityPct = 45,
        )
        listOf(WidgetType.CLOCK_ANALOG, WidgetType.BATTERY, WidgetType.CALENDAR, WidgetType.WEATHER).forEach { type ->
            val cfg = WidgetConfig(appWidgetId = 7, widgetType = type.name)
            val bmp = WidgetBitmapRenderer.render(
                config = cfg,
                widthPx = 420,
                heightPx = 420,
                includeDynamicContent = true,
                batteryState = battery,
                weather = weather,
            )
            assertEquals(420, bmp.width)
            assertEquals(420, bmp.height)
            bmp.recycle()
        }
    }
}
