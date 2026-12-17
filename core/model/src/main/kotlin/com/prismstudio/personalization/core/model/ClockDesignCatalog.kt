package com.prismstudio.personalization.core.model

enum class ClockDesignCategory(val title: String) {
    DIGITAL("Digital"),
    ANALOG("Analog"),
}

data class ClockDesignPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ClockDesignCategory,
    val defaultFontFamily: String = "SANS",
    val supportsWallpaper: Boolean = true,
    val supportsWidget: Boolean = true,
)

object ClockDesignCatalog {
    val designs: List<ClockDesignPreset> = listOf(
        ClockDesignPreset(
            id = "DIGITAL_BOLD",
            title = "Editorial Bold",
            subtitle = "Crisp heavy numerals with clean date line",
            category = ClockDesignCategory.DIGITAL,
            defaultFontFamily = "SANS",
        ),
        ClockDesignPreset(
            id = "DIGITAL_MINIMAL",
            title = "Minimal Thin",
            subtitle = "Light weight with hairline rule",
            category = ClockDesignCategory.DIGITAL,
            defaultFontFamily = "SANS",
        ),
        ClockDesignPreset(
            id = "DIGITAL_SERIF",
            title = "Editorial Serif",
            subtitle = "Classic high-contrast serif typography",
            category = ClockDesignCategory.DIGITAL,
            defaultFontFamily = "SERIF",
        ),
        ClockDesignPreset(
            id = "DIGITAL_STACKED",
            title = "Stacked Time",
            subtitle = "Large two-line HH / MM architectural stack",
            category = ClockDesignCategory.DIGITAL,
            defaultFontFamily = "SANS",
        ),
        ClockDesignPreset(
            id = "DIGITAL_DOT_MATRIX",
            title = "Dot Matrix",
            subtitle = "Precision 5×7 dot-grid numerals",
            category = ClockDesignCategory.DIGITAL,
            defaultFontFamily = "MONO",
        ),
        ClockDesignPreset(
            id = "DIGITAL_OUTLINE",
            title = "Hollow Outline",
            subtitle = "Stroked wireframe numerals",
            category = ClockDesignCategory.DIGITAL,
            defaultFontFamily = "SANS",
        ),
        ClockDesignPreset(
            id = "DIGITAL_GLASS",
            title = "Liquid Glass",
            subtitle = "Refracted optical glass numerals",
            category = ClockDesignCategory.DIGITAL,
            defaultFontFamily = "SANS",
        ),
        ClockDesignPreset(
            id = "DIGITAL_GRADIENT",
            title = "Prism Gradient",
            subtitle = "Multi-stop cyan-to-violet gradient type",
            category = ClockDesignCategory.DIGITAL,
            defaultFontFamily = "SANS",
        ),
        ClockDesignPreset(
            id = "ANALOG_CLASSIC",
            title = "Classic Dial",
            subtitle = "12-tick dial with precision hands",
            category = ClockDesignCategory.ANALOG,
        ),
        ClockDesignPreset(
            id = "ANALOG_MINIMAL",
            title = "Minimal Hands",
            subtitle = "Borderless cardinal-dot face with accent hand",
            category = ClockDesignCategory.ANALOG,
        ),
        ClockDesignPreset(
            id = "ANALOG_ORBITAL",
            title = "Orbital Ring",
            subtitle = "Concentric ring markers with sweeping hands",
            category = ClockDesignCategory.ANALOG,
        ),
        ClockDesignPreset(
            id = "ANALOG_GLASS",
            title = "Glass Dial",
            subtitle = "Translucent dial with refracted rim",
            category = ClockDesignCategory.ANALOG,
        ),
    )

    fun findOrDefault(id: String?): ClockDesignPreset =
        designs.firstOrNull { it.id == id } ?: designs.first()
}
