package com.prismstudio.personalization.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigModelsTest {

    @Test
    fun `theme config round trip preserves schema version and liquid glass look`() {
        val original = ThemeConfig(
            id = "obsidian-prism",
            name = "Obsidian Prism",
            primaryColorHex = 0xFF7DF9FF,
            accentColorHex = 0xFFA855F7,
            surfaceColorHex = 0xFF05070B,
            isAmoled = true,
            glassMaterial = GlassMaterialConfig(look = LiquidGlassLook.PRISM, intensity = 0.85f),
        )

        val json = ConfigJson.encode(original)
        val decoded = ConfigJson.decode<ThemeConfig>(json)

        assertEquals(CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(original, decoded)
    }

    @Test
    fun `unknown future fields are ignored safely during decoding`() {
        val raw = """
            {
              "schemaVersion": 2,
              "id": "scene-1",
              "name": "Orbital",
              "sceneType": "LIQUID_GLASS_ORBS",
              "futureExperimentalFlag": true
            }
        """.trimIndent()

        val decoded = ConfigJson.decode<SceneConfig>(raw)
        assertEquals("scene-1", decoded.id)
        assertEquals(SceneType.LIQUID_GLASS_ORBS, decoded.sceneType)
        assertTrue(decoded.touchEnabled)
    }

    @Test
    fun `legacy v1 widget config JSON with CLOCK and BATTERY decodes with backward-compatible defaults`() {
        val clockJson = """
            {
              "schemaVersion": 1,
              "appWidgetId": 101,
              "widgetType": "CLOCK",
              "stylePreset": "FROST",
              "primaryColorHex": 4294967295,
              "backgroundColorHex": 4278848788,
              "typographyScale": 1.2,
              "dataSource": "SYSTEM_TIME",
              "updateIntervalMinutes": 15
            }
        """.trimIndent()

        val batteryJson = """
            {
              "schemaVersion": 1,
              "appWidgetId": 202,
              "widgetType": "BATTERY"
            }
        """.trimIndent()

        val decodedClock = ConfigJson.decode<WidgetConfig>(clockJson)
        assertEquals(101, decodedClock.appWidgetId)
        assertEquals("CLOCK", decodedClock.widgetType)
        assertEquals(WidgetType.CLOCK_DIGITAL, decodedClock.resolvedWidgetType())
        assertEquals(ClockMode.DIGITAL, decodedClock.clockMode)
        assertEquals(ClockFormat.HOUR_24, decodedClock.clockFormat)
        assertEquals(WidgetSurfaceStyle.LIQUID_GLASS, decodedClock.surfaceStyle)
        assertEquals(1.2f, decodedClock.typographyScale)

        val decodedBattery = ConfigJson.decode<WidgetConfig>(batteryJson)
        assertEquals(202, decodedBattery.appWidgetId)
        assertEquals(WidgetType.BATTERY, decodedBattery.resolvedWidgetType())
        assertEquals(WidgetType.CLOCK_ANALOG, WidgetType.fromRaw("ANALOG_CLOCK"))
        assertEquals(WidgetType.WEATHER, WidgetType.fromRaw("weather"))
    }

    @Test
    fun `full P3 to P5 widget config round trips cleanly`() {
        val original = WidgetConfig(
            appWidgetId = 77,
            widgetType = WidgetType.WEATHER.name,
            stylePreset = LiquidGlassLook.CRYSTAL,
            clockMode = ClockMode.ANALOG,
            clockFormat = ClockFormat.HOUR_12,
            surfaceStyle = WidgetSurfaceStyle.AMOLED,
            fontFamily = "MONO",
            accentColorHex = 0xFFFFD166,
            showDate = false,
            showSeconds = true,
            cornerRadiusDp = 28f,
            backdropOpacity = 0.92f,
            blurIntensity = 0.4f,
            paddingDp = 20f,
            elementSpacingDp = 10f,
            textAlignment = WidgetTextAlignment.CENTER,
            fontWeight = 600,
            customLabel = "Bengaluru Studio",
            cityQuery = "Bengaluru",
            latitude = 12.9716,
            longitude = 77.5946,
            useCurrentLocation = false,
            tempUnit = "F",
            calendarStyle = "AGENDA_COMPACT",
        )

        val json = ConfigJson.encode(original)
        val decoded = ConfigJson.decode<WidgetConfig>(json)

        assertEquals(original, decoded)
        assertEquals(WidgetType.WEATHER, decoded.resolvedWidgetType())
    }

    @Test
    fun `scene config supports ribbons wave field clock overlay and depth config`() {
        val original = SceneConfig(
            id = "ribbons-1",
            name = "Silk Ribbons",
            sceneType = SceneType.FLUID_RIBBONS,
            primaryColorHex = 0xFF38BDF8,
            secondaryColorHex = 0xFFC084FC,
            backgroundColorHex = 0xFF000000,
            glassIntensity = 0.8f,
            particleDensity = 1.4f,
            clockOverlay = ClockOverlayConfig(
                enabled = true,
                is24Hour = false,
                showSeconds = true,
                positionY = 0.35f,
            ),
            depthConfig = DepthCompositionConfig(
                id = "depth-1",
                sourceImageUri = "file:///tmp/photo.jpg",
                foregroundMaskUri = "file:///tmp/mask.png",
                segmentationBackend = "MEDIAPIPE_SELFIE",
                featherRadiusPx = 6f,
            ),
        )

        val waveScene = original.copy(id = "wave-1", sceneType = SceneType.WAVE_FIELD, depthConfig = null)
        val encodedWave = ConfigJson.encode(waveScene)
        assertFalse(encodedWave.contains("\"depthConfig\":null"))

        val decoded = ConfigJson.decode<SceneConfig>(ConfigJson.encode(original))
        assertEquals(original, decoded)
        assertNull(ConfigJson.decode<SceneConfig>(encodedWave).depthConfig)
    }

    @Test
    fun `weather snapshot battery state and geocoding location serialize with open meteo attribution`() {
        val weather = WeatherSnapshot(
            latitude = 28.6139,
            longitude = 77.2090,
            cityName = "New Delhi",
            country = "India",
            temperatureC = 31.5,
            apparentTempC = 33.0,
            humidityPct = 42,
            windSpeedKmh = 9.4,
            weatherCode = 1,
            isDay = true,
            dailyMinC = 22.0,
            dailyMaxC = 34.0,
            fetchedAtEpochMs = 1_700_000_000_000L,
            isStale = false,
            errorMessage = null,
        )
        val weatherJson = ConfigJson.encode(weather)
        assertFalse(weatherJson.contains("\"errorMessage\":null"))
        val decodedWeather = ConfigJson.decode<WeatherSnapshot>(weatherJson)
        assertEquals("Weather data by Open-Meteo.com", decodedWeather.attribution)
        assertEquals(weather, decodedWeather)

        val battery = BatteryWidgetState(levelPercent = 87, isCharging = true, statusText = "CHARGING", deviceLabel = "S24")
        assertEquals(battery, ConfigJson.decode<BatteryWidgetState>(ConfigJson.encode(battery)))

        val geo = GeocodingLocation(id = 1261481L, name = "New Delhi", country = "India", admin1 = "Delhi", latitude = 28.6139, longitude = 77.2090, timezone = "Asia/Kolkata")
        assertEquals(geo, ConfigJson.decode<GeocodingLocation>(ConfigJson.encode(geo)))
    }
}
