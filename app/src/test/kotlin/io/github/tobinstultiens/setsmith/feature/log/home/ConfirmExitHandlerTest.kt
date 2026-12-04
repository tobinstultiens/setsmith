package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** "Confirm before exit" (SET-01): Back on the home screen asks first, when the setting is on. */
@RunWith(RobolectricTestRunner::class)
class ConfirmExitHandlerTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var exits = 0

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun setContent(enabled: Boolean) {
        composeRule.setContent { SetsmithTheme { ConfirmExitHandler(enabled = enabled, onExit = { exits++ }) } }
    }

    @Test
    fun `back asks first, staying keeps the app open and leaving exits`() {
        setContent(enabled = true)

        pressBack()
        composeRule.onNodeWithText("Leave Setsmith?").assertIsDisplayed()
        assertEquals(0, exits)

        composeRule.onNodeWithText("Stay").performClick()
        composeRule.onNodeWithText("Leave Setsmith?").assertDoesNotExist()
        assertEquals(0, exits)

        pressBack()
        composeRule.onNodeWithText("Leave").performClick()
        assertEquals(1, exits)
    }

    @Test
    fun `with the setting off back is not intercepted and nothing is asked`() {
        setContent(enabled = false)

        pressBack()

        composeRule.onNodeWithText("Leave Setsmith?").assertDoesNotExist()
        assertEquals(0, exits)
    }
}
