package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `home screen shows the app name`() {
        composeRule.setContent { HomeScreen() }

        composeRule.onNodeWithText("Setsmith").assertIsDisplayed()
    }
}
