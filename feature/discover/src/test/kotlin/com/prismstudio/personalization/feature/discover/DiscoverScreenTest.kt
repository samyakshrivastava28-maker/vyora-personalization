package com.prismstudio.personalization.feature.discover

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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiscoverScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `discover renders editorial hero, quick destinations, and material chips without clipping`() {
        composeRule.setContent {
            StudioTheme(amoledMode = true) {
                DiscoverScreen()
            }
        }

        composeRule.onNodeWithText("VYORA").assertIsDisplayed()
        composeRule.onNodeWithText("Explore Wallpapers").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Wallpapers"))
        composeRule.onAllNodesWithText("Wallpapers").onFirst().assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Surface Material Style"))
        composeRule.onNodeWithText("Surface Material Style").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction())[1].performScrollToNode(hasText("Amoled"))
        composeRule.onNodeWithText("Amoled").performClick()
        composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Material • Amoled"))
        composeRule.onNodeWithText("Material • Amoled").assertIsDisplayed()
    }
}
