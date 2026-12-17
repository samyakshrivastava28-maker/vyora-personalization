package com.prismstudio.personalization.feature.wallpapers

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
    fun `guided wallpaper editor starts clean and supports independent multi-object glass layers`() {
        composeRule.setContent {
            StudioTheme(amoledMode = true) {
                WallpapersScreen(enableGlPreview = false)
            }
        }

        composeRule.onNodeWithText("Aurora Titanium").performClick()
        composeRule.onNodeWithText("Customize").performClick()

        // Guided section tabs + Clock & Time gallery
        composeRule.onNodeWithText("Clock & Time").assertIsDisplayed()
        composeRule.onNodeWithText("Show Clock on Wallpaper").assertIsDisplayed()
        composeRule.onNodeWithText("Clock & Time Gallery").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Editorial Bold").assertIsDisplayed()

        // Glass Objects starts with zero objects
        composeRule.onNodeWithText("Glass Objects").performClick()
        composeRule.onNodeWithText("No glass objects added").assertIsDisplayed()

        // Add two objects independently, remove first, second remains, remove second -> empty state
        composeRule.onNodeWithText("Add Glass Object").performClick()
        composeRule.onNodeWithText("Glass Layer 1").assertIsDisplayed()
        composeRule.onNodeWithText("Add Glass Object").performClick()
        composeRule.onNodeWithText("Glass Layer 2").assertIsDisplayed()

        composeRule.onAllNodesWithText("Remove").onFirst().performClick()
        composeRule.onNodeWithText("Glass Layer 2").assertIsDisplayed()

        composeRule.onAllNodesWithText("Remove").onFirst().performClick()
        composeRule.onNodeWithText("No glass objects added").assertIsDisplayed()

        // Colors & Motion sections remain focused
        composeRule.onNodeWithText("Color").performClick()
        composeRule.onNodeWithText("Full Color Studio").assertIsDisplayed()
        composeRule.onNodeWithText("Motion").performClick()
        composeRule.onNodeWithText("Motion Feel").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Apply").assertIsDisplayed()
    }
}
