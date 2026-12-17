package com.prismstudio.personalization.feature.widgets

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.prismstudio.personalization.core.designsystem.StudioTheme
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetType
import com.prismstudio.personalization.engine.widget.WidgetBitmapRenderer
import com.prismstudio.personalization.engine.widget.WidgetPresetCatalog
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `widget studio offers 20+ presets, new families, and weather configurator`() {
        assertTrue(WidgetPresetCatalog.presets.size >= 20)
        listOf(WidgetType.WORLD_CLOCK, WidgetType.COUNTDOWN, WidgetType.NOTES).forEach { family ->
            val bmp = WidgetBitmapRenderer.render(WidgetConfig(widgetType = family.name), 400, 200)
            assertTrue(bmp.width == 400 && bmp.height == 200)
        }

        composeRule.setContent {
            StudioTheme(amoledMode = true) {
                WidgetsScreen()
            }
        }

        composeRule.onNodeWithText("Widget Studio").assertIsDisplayed()
        composeRule.onNodeWithText("Design Gallery (${WidgetPresetCatalog.presets.size} Presets)").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Weather"))
        composeRule.onNodeWithText("Weather").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Weather City (Open-Meteo)"))
        composeRule.onNodeWithText("Weather City (Open-Meteo)").assertIsDisplayed()
    }
}
