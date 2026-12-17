package com.prismstudio.personalization.feature.studio

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.prismstudio.personalization.core.common.DeviceCapabilities
import com.prismstudio.personalization.core.data.UserPreferences
import com.prismstudio.personalization.core.designsystem.StudioTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudioScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `studio displays personal library and reveals device compatibility only under advanced`() {
        val caps = DeviceCapabilities(
            sdkInt = 35,
            manufacturer = "Samsung",
            model = "SM-S921B",
            totalRamMb = 8192,
            glesVersionMajor = 3,
            hasGyroscope = true,
            supportsRuntimeShader = true,
            supportsRenderEffect = true,
            supportsLockScreenWallpaper = true,
        )
        composeRule.setContent {
            StudioTheme(amoledMode = true) {
                StudioScreen(
                    capabilities = caps,
                    preferences = UserPreferences(),
                    onSelectThemeMode = {},
                )
            }
        }

        composeRule.onNodeWithText("My Studio").assertIsDisplayed()
        composeRule.onNodeWithText("Your Studio Library is Empty").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Show"))
        composeRule.onNodeWithText("Show").performClick()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Samsung SM-S921B • Android API 35"))
        composeRule.onNodeWithText("Samsung SM-S921B • Android API 35").assertIsDisplayed()
    }
}
