package com.prismstudio.personalization.feature.widgets

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.prismstudio.personalization.core.designsystem.StudioTheme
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
    fun `widget studio switches categories and reveals weather city configurator`() {
        composeRule.setContent {
            StudioTheme(amoledMode = true) {
                WidgetsScreen()
            }
        }

        composeRule.onNodeWithText("Widget Studio").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("WEATHER"))
        composeRule.onNodeWithText("WEATHER").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Weather City (Open-Meteo)"))
        composeRule.onNodeWithText("Weather City (Open-Meteo)").assertIsDisplayed()
    }
}
