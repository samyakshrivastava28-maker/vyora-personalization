package com.prismstudio.personalization.feature.wallpapers

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.prismstudio.personalization.core.designsystem.StudioTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WallpapersScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `tapping wallpaper opens customizer with Clock, Glass & Color, and Motion tabs`() {
        composeRule.setContent {
            StudioTheme(amoledMode = true) {
                WallpapersScreen(enableGlPreview = false)
            }
        }

        composeRule.onNodeWithText("Skyline Depth").performClick()
        composeRule.onNodeWithText("Live Clock Overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Glass & Color").performClick()
        composeRule.onNodeWithText("Glass Material").assertIsDisplayed()
        composeRule.onNodeWithText("Motion").performClick()
        composeRule.onNodeWithText("Gyroscope 3D Tilt").assertIsDisplayed()
        composeRule.onNodeWithText("Save & Apply").assertIsDisplayed()
    }
}
