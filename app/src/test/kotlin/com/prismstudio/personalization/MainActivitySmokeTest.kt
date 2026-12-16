package com.prismstudio.personalization

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.prismstudio.personalization.ui.requiredRuntimePermissions
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class MainActivitySmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun grantRuntimePermissions() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(*requiredRuntimePermissions())
    }

    @Test
    fun launches_dismissesIntro_andNavigatesAcrossAllFiveTabs() {
        if (composeRule.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("Skip").performClick()
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Collection").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Discover").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("VYORA").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Widgets").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Widget Studio").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Create").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Depth Photo Studio").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("My Studio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("My Studio").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Wallpapers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Collection").assertIsDisplayed()
    }
}
