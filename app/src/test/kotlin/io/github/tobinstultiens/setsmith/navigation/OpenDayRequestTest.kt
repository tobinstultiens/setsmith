package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A tap on the workout timer's notification (LOG-10) opens the home screen on today: each request is applied once,
 * also after the activity was recreated, and a new one applies again.
 */
@RunWith(RobolectricTestRunner::class)
class OpenDayRequestTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `each request opens the home screen on its day once, also across a recreation`() {
        val restoration = StateRestorationTester(composeRule)
        var request by mutableStateOf<DayRequest?>(null)
        restoration.setContent {
            SetsmithNavDisplay(home = { key, _ -> Text("home ${key.date} ${key.request}") }, openDay = request)
        }
        composeRule.onNodeWithText("home null 0").assertIsDisplayed()

        request = DayRequest(1, "2026-12-03")
        composeRule.onNodeWithText("home 2026-12-03 1").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("home 2026-12-03 1").assertIsDisplayed()

        request = DayRequest(2, "2026-12-03")
        composeRule.onNodeWithText("home 2026-12-03 2").assertIsDisplayed()
    }
}
