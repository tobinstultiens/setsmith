package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent() {
        val viewModel = HomeViewModel(CurrentDate(fixedClock("2026-12-02T12:00:00Z")), FakeSettingsRepository())
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(home = { HomeRoute(onNavigate = it, viewModel = viewModel) })
            }
        }
    }

    @Test
    fun `menu opens a placeholder and back returns to the home screen`() {
        setContent()
        composeRule.onNodeWithText("Dec 2, 2026").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Routines").performClick()

        composeRule.onNodeWithText("Coming soon.").assertIsDisplayed()
        composeRule.onNodeWithText("Dec 2, 2026").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Dec 2, 2026").assertIsDisplayed()
    }

    @Test
    fun `calendar and add exercise actions open placeholders`() {
        setContent()

        composeRule.onNodeWithContentDescription("Calendar").performClick()
        composeRule.onNodeWithText("Coming soon.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithContentDescription("Add exercise").performClick()
        composeRule.onNodeWithText("Coming soon.").assertIsDisplayed()
    }

    @Test
    fun `theme entry in the menu cycles the stored choice`() {
        setContent()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Theme: Follow system").performClick()

        composeRule.onNodeWithText("Theme: Light").assertIsDisplayed()
    }

    @Test
    fun `top bar actions have content descriptions and touch targets of at least 48 dp`() {
        setContent()

        for (description in listOf("Calendar", "Add exercise", "More options")) {
            composeRule
                .onNodeWithContentDescription(description)
                .assertContentDescriptionEquals(description)
                .assertHasClickAction()
            // Material keeps a 40 dp button visually and extends its touch area to 48 dp.
            val touch = composeRule.onNodeWithContentDescription(description).fetchSemanticsNode().touchBoundsInRoot
            val density = composeRule.density.density
            assertTrue("$description touch width", touch.width / density >= 48f - 0.5f)
            assertTrue("$description touch height", touch.height / density >= 48f - 0.5f)
        }
    }
}
