package com.prismstudio.personalization.engine.widget

import com.prismstudio.personalization.core.model.ClockFormat
import com.prismstudio.personalization.core.model.ClockMode
import com.prismstudio.personalization.core.model.LiquidGlassLook
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetSurfaceStyle
import com.prismstudio.personalization.core.model.WidgetTextAlignment
import com.prismstudio.personalization.core.model.WidgetType

data class WidgetDesignPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val widgetType: WidgetType,
    val sizeLabel: String,
    val isSquare: Boolean = false,
    val applyToConfig: (WidgetConfig) -> WidgetConfig,
)

object WidgetPresetCatalog {
    val presets: List<WidgetDesignPreset> = listOf(
        // Digital Clocks (6)
        WidgetDesignPreset(
            id = "clock-digital-glass",
            title = "Glass Digital",
            subtitle = "Refracted frost card • Clean sans time",
            widgetType = WidgetType.CLOCK_DIGITAL,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_DIGITAL.name,
                clockMode = ClockMode.DIGITAL,
                clockDesignId = "DIGITAL_BOLD",
                surfaceStyle = WidgetSurfaceStyle.LIQUID_GLASS,
                stylePreset = LiquidGlassLook.CRYSTAL,
                fontFamily = "SANS",
                textAlignment = WidgetTextAlignment.CENTER,
                cornerRadiusDp = 26f,
            )
        },
        WidgetDesignPreset(
            id = "clock-digital-minimal",
            title = "Minimal Thin",
            subtitle = "Hairline rule • Lightweight spacing",
            widgetType = WidgetType.CLOCK_DIGITAL,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_DIGITAL.name,
                clockMode = ClockMode.DIGITAL,
                clockDesignId = "DIGITAL_MINIMAL",
                surfaceStyle = WidgetSurfaceStyle.TRANSPARENT,
                fontFamily = "SANS",
                textAlignment = WidgetTextAlignment.CENTER,
                cornerRadiusDp = 20f,
            )
        },
        WidgetDesignPreset(
            id = "clock-digital-stacked",
            title = "Stacked Architectural",
            subtitle = "Two-line HH / MM bold stack",
            widgetType = WidgetType.CLOCK_DIGITAL,
            sizeLabel = "2×2",
            isSquare = true,
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_DIGITAL.name,
                clockMode = ClockMode.DIGITAL,
                clockDesignId = "DIGITAL_STACKED",
                surfaceStyle = WidgetSurfaceStyle.AMOLED,
                fontFamily = "SANS",
                textAlignment = WidgetTextAlignment.CENTER,
                cornerRadiusDp = 24f,
            )
        },
        WidgetDesignPreset(
            id = "clock-digital-dot-matrix",
            title = "Dot Matrix LED",
            subtitle = "Precision 5×7 dot-grid numerals",
            widgetType = WidgetType.CLOCK_DIGITAL,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_DIGITAL.name,
                clockMode = ClockMode.DIGITAL,
                clockDesignId = "DIGITAL_DOT_MATRIX",
                surfaceStyle = WidgetSurfaceStyle.AMOLED,
                fontFamily = "MONO",
                textAlignment = WidgetTextAlignment.CENTER,
                cornerRadiusDp = 22f,
            )
        },
        WidgetDesignPreset(
            id = "clock-digital-serif",
            title = "Editorial Serif",
            subtitle = "Classic high-contrast serif numerals",
            widgetType = WidgetType.CLOCK_DIGITAL,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_DIGITAL.name,
                clockMode = ClockMode.DIGITAL,
                clockDesignId = "DIGITAL_SERIF",
                surfaceStyle = WidgetSurfaceStyle.SOLID,
                fontFamily = "SERIF",
                textAlignment = WidgetTextAlignment.START,
                cornerRadiusDp = 20f,
            )
        },
        WidgetDesignPreset(
            id = "clock-digital-gradient",
            title = "Prism Gradient",
            subtitle = "Cyan-to-violet gradient surface",
            widgetType = WidgetType.CLOCK_DIGITAL,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_DIGITAL.name,
                clockMode = ClockMode.DIGITAL,
                clockDesignId = "DIGITAL_GRADIENT",
                surfaceStyle = WidgetSurfaceStyle.GRADIENT,
                fontFamily = "SANS",
                textAlignment = WidgetTextAlignment.CENTER,
                cornerRadiusDp = 28f,
            )
        },

        // Analog Clocks (4)
        WidgetDesignPreset(
            id = "clock-analog-classic",
            title = "Classic Dial",
            subtitle = "12-tick dark dial • Crisp hands",
            widgetType = WidgetType.CLOCK_ANALOG,
            sizeLabel = "2×2",
            isSquare = true,
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_ANALOG.name,
                clockMode = ClockMode.ANALOG,
                clockDesignId = "ANALOG_CLASSIC",
                surfaceStyle = WidgetSurfaceStyle.SOLID,
                cornerRadiusDp = 28f,
            )
        },
        WidgetDesignPreset(
            id = "clock-analog-minimal",
            title = "Minimal Hands",
            subtitle = "Cardinal dots • Accent sweep hand",
            widgetType = WidgetType.CLOCK_ANALOG,
            sizeLabel = "2×2",
            isSquare = true,
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_ANALOG.name,
                clockMode = ClockMode.ANALOG,
                clockDesignId = "ANALOG_MINIMAL",
                surfaceStyle = WidgetSurfaceStyle.AMOLED,
                cornerRadiusDp = 999f,
            )
        },
        WidgetDesignPreset(
            id = "clock-analog-orbital",
            title = "Orbital Ring",
            subtitle = "Concentric glowing dial rings",
            widgetType = WidgetType.CLOCK_ANALOG,
            sizeLabel = "2×2",
            isSquare = true,
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_ANALOG.name,
                clockMode = ClockMode.ANALOG,
                clockDesignId = "ANALOG_ORBITAL",
                surfaceStyle = WidgetSurfaceStyle.GRADIENT,
                cornerRadiusDp = 32f,
            )
        },
        WidgetDesignPreset(
            id = "clock-analog-glass",
            title = "Liquid Glass Dial",
            subtitle = "Translucent rim • Frosted glass face",
            widgetType = WidgetType.CLOCK_ANALOG,
            sizeLabel = "2×2",
            isSquare = true,
        ) {
            it.copy(
                widgetType = WidgetType.CLOCK_ANALOG.name,
                clockMode = ClockMode.ANALOG,
                clockDesignId = "ANALOG_GLASS",
                surfaceStyle = WidgetSurfaceStyle.LIQUID_GLASS,
                stylePreset = LiquidGlassLook.PRISM,
                cornerRadiusDp = 30f,
            )
        },

        // World Clock (2) - NEW FAMILY
        WidgetDesignPreset(
            id = "world-clock-london",
            title = "World Clock • London",
            subtitle = "Live timezone & UTC offset",
            widgetType = WidgetType.WORLD_CLOCK,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.WORLD_CLOCK.name,
                worldCityName = "London",
                worldZoneId = "Europe/London",
                surfaceStyle = WidgetSurfaceStyle.LIQUID_GLASS,
                clockFormat = ClockFormat.HOUR_24,
                cornerRadiusDp = 24f,
            )
        },
        WidgetDesignPreset(
            id = "world-clock-tokyo",
            title = "World Clock • Tokyo",
            subtitle = "AMOLED timezone card",
            widgetType = WidgetType.WORLD_CLOCK,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.WORLD_CLOCK.name,
                worldCityName = "Tokyo",
                worldZoneId = "Asia/Tokyo",
                surfaceStyle = WidgetSurfaceStyle.AMOLED,
                clockFormat = ClockFormat.HOUR_24,
                cornerRadiusDp = 20f,
            )
        },

        // Countdown (2) - NEW FAMILY
        WidgetDesignPreset(
            id = "countdown-glass",
            title = "Event Countdown",
            subtitle = "Days & hours to target date",
            widgetType = WidgetType.COUNTDOWN,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.COUNTDOWN.name,
                countdownTitle = "Launch Day",
                surfaceStyle = WidgetSurfaceStyle.LIQUID_GLASS,
                cornerRadiusDp = 24f,
            )
        },
        WidgetDesignPreset(
            id = "countdown-minimal",
            title = "Minimal Milestone",
            subtitle = "High-contrast dark countdown",
            widgetType = WidgetType.COUNTDOWN,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.COUNTDOWN.name,
                countdownTitle = "Next Trip",
                surfaceStyle = WidgetSurfaceStyle.AMOLED,
                cornerRadiusDp = 18f,
            )
        },

        // Quick Notes (2) - NEW FAMILY
        WidgetDesignPreset(
            id = "notes-glass",
            title = "Frosted Quick Note",
            subtitle = "Pinned reminder on home screen",
            widgetType = WidgetType.NOTES,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.NOTES.name,
                notesText = "Focus on what matters today.",
                surfaceStyle = WidgetSurfaceStyle.LIQUID_GLASS,
                cornerRadiusDp = 24f,
            )
        },
        WidgetDesignPreset(
            id = "notes-amoled",
            title = "AMOLED Sticky Note",
            subtitle = "Pure black crisp typography",
            widgetType = WidgetType.NOTES,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.NOTES.name,
                notesText = "Ship clean, reliable work.",
                surfaceStyle = WidgetSurfaceStyle.AMOLED,
                cornerRadiusDp = 18f,
            )
        },

        // Battery (2)
        WidgetDesignPreset(
            id = "battery-ring-glass",
            title = "Battery Glass Ring",
            subtitle = "Live charge ring & status",
            widgetType = WidgetType.BATTERY,
            sizeLabel = "2×2",
            isSquare = true,
        ) {
            it.copy(
                widgetType = WidgetType.BATTERY.name,
                surfaceStyle = WidgetSurfaceStyle.LIQUID_GLASS,
                cornerRadiusDp = 28f,
            )
        },
        WidgetDesignPreset(
            id = "battery-amoled-gauge",
            title = "Battery AMOLED Gauge",
            subtitle = "High-contrast OLED power dial",
            widgetType = WidgetType.BATTERY,
            sizeLabel = "2×2",
            isSquare = true,
        ) {
            it.copy(
                widgetType = WidgetType.BATTERY.name,
                surfaceStyle = WidgetSurfaceStyle.AMOLED,
                cornerRadiusDp = 22f,
            )
        },

        // Calendar (2)
        WidgetDesignPreset(
            id = "calendar-month-glass",
            title = "Monthly Glass Grid",
            subtitle = "Full month with today highlight",
            widgetType = WidgetType.CALENDAR,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.CALENDAR.name,
                calendarStyle = "MONTH_GRID",
                surfaceStyle = WidgetSurfaceStyle.LIQUID_GLASS,
                cornerRadiusDp = 24f,
            )
        },
        WidgetDesignPreset(
            id = "calendar-today-focus",
            title = "Today Focus",
            subtitle = "Large day number & weekday",
            widgetType = WidgetType.CALENDAR,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.CALENDAR.name,
                calendarStyle = "TODAY_FOCUS",
                surfaceStyle = WidgetSurfaceStyle.GRADIENT,
                cornerRadiusDp = 24f,
            )
        },

        // Weather (2)
        WidgetDesignPreset(
            id = "weather-glass-card",
            title = "Weather Glass Card",
            subtitle = "Live Open-Meteo temp & wind",
            widgetType = WidgetType.WEATHER,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.WEATHER.name,
                surfaceStyle = WidgetSurfaceStyle.LIQUID_GLASS,
                cornerRadiusDp = 24f,
            )
        },
        WidgetDesignPreset(
            id = "weather-amoled-pill",
            title = "Weather Minimal OLED",
            subtitle = "Clean dark forecast card",
            widgetType = WidgetType.WEATHER,
            sizeLabel = "4×2",
        ) {
            it.copy(
                widgetType = WidgetType.WEATHER.name,
                surfaceStyle = WidgetSurfaceStyle.AMOLED,
                cornerRadiusDp = 20f,
            )
        },
    )
}
