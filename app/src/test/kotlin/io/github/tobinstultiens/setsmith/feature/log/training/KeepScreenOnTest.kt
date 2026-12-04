package io.github.tobinstultiens.setsmith.feature.log.training

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** "Keep screen on" (SET-01): the window is kept awake while the training screen is shown and the setting is on. */
@RunWith(RobolectricTestRunner::class)
class KeepScreenOnTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the flag is set while the setting is on and the screen is shown, and cleared when it is off or left`() {
        var view: View? = null
        var keep by mutableStateOf(false)
        var shown by mutableStateOf(true)
        composeRule.setContent {
            view = LocalView.current
            if (shown) KeepScreenOn(keep)
        }
        assertFalse(view!!.keepScreenOn)

        keep = true
        composeRule.waitForIdle()
        assertTrue(view!!.keepScreenOn)

        keep = false
        composeRule.waitForIdle()
        assertFalse(view!!.keepScreenOn)

        keep = true
        composeRule.waitForIdle()
        assertTrue(view!!.keepScreenOn)
        // Leaving the screen (it is no longer composed) stops keeping the display awake.
        shown = false
        composeRule.waitForIdle()
        assertFalse(view!!.keepScreenOn)
    }
}
