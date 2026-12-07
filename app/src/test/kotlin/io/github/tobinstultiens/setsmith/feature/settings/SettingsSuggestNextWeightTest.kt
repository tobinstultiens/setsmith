package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * "Suggest the next weight" in Settings (EFF-05, board `Settings.dc.html`): a switch row in the Workout section after
 * "Drop steps", with the board's explanation, on by default, and stored at once when switched.
 */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class SettingsSuggestNextWeightTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixture = SettingsFixture()
    private val viewModel = fixture.viewModel()

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme { SettingsRoute(onNavigate = {}, onBack = {}, viewModel = viewModel) }
        }
    }

    private fun row() = composeRule.onNodeWithText("Suggest the next weight", substring = true)

    private fun stored() = runBlocking { fixture.settings.suggestNextWeight.first() }

    @Test
    fun `the switch sits after Drop steps with the board's explanation, on by default`() {
        setContent()
        row().performScrollTo()
        composeRule
            .onNodeWithText(
                "For routine sets with a rep range: one step up when every set reached the top of the range, " +
                    "one step down when a set fell short of it.",
                substring = true,
            ).assertExists()
        row().assertIsOn()
        val tops =
            listOf("Drop steps", "Suggest the next weight", "Track personal records").map {
                composeRule.onNodeWithText(it, substring = true).getUnclippedBoundsInRoot().top
            }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun `switching it off stores it at once, and on again`() {
        setContent()
        row().performScrollTo().performClick()
        row().assertIsOff()
        assertEquals(false, stored())

        row().performClick()
        row().assertIsOn()
        assertEquals(true, stored())
    }
}
