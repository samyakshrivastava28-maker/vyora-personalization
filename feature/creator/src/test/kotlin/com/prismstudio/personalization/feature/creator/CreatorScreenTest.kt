package com.prismstudio.personalization.feature.creator

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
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
class CreatorScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `creator screen switches between 3D Motion Studio and Depth Photo Studio`() {
        composeRule.setContent {
            StudioTheme(amoledMode = true) {
                CreatorScreen(enableGlPreview = false)
            }
        }

        composeRule.onAllNodesWithText("3D Motion Studio").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("Depth Photo Studio").performClick()
        composeRule.onNodeWithText("Select Photo From Gallery").assertIsDisplayed()
    }
}
