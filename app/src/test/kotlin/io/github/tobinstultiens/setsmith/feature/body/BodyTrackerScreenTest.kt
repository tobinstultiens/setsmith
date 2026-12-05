package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BodyTrackerScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()

    private val clock = fixedClock("2026-12-02T07:30:00Z")
    private val fakeViewModels = FakeBodyTrackerViewModels(repository, settings, clock)

    private fun openTrackerFromHomeMenu() = composeRule.openBodyTrackerFromHomeMenu(fakeViewModels, settings, clock)

    @Test
    fun `adding an entry shows it as the latest value and in the history`() {
        openTrackerFromHomeMenu()
        composeRule.onNodeWithText("Body Weight").assertIsDisplayed()
        composeRule.onNodeWithText("Body Fat").assertIsDisplayed()
        composeRule.onNodeWithText("Neck").assertDoesNotExist()

        composeRule.onNodeWithText("Body Weight").performClick()
        composeRule.onNodeWithText("No entries yet.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add entry").performClick()

        composeRule.onNodeWithText("New entry").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Value").performTextReplacement("81.5")
        composeRule.onNode(hasSetTextAction() and hasText("Comment")).performTextInput("morning weigh-in")
        composeRule.onNodeWithContentDescription("Save").performClick()

        composeRule.onNodeWithText("81.5 kg").assertIsDisplayed()
        composeRule.onNodeWithText("morning weigh-in").assertIsDisplayed()
        composeRule.onNodeWithText("No entries yet.").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("81.5 kg").assertIsDisplayed()
        val stored = runBlocking { repository.observeEntries(1).first().single() }
        assertEquals(81.5, stored.value, 0.0)
        assertEquals("morning weigh-in", stored.comment)
    }

    @Test
    fun `reset asks for confirmation and then deletes the entries`() {
        openTrackerFromHomeMenu()
        composeRule.onNodeWithText("Body Weight").performClick()
        composeRule.onNodeWithContentDescription("Add entry").performClick()
        composeRule.onNodeWithContentDescription("Value").performTextReplacement("80")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("80 kg").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Reset").performClick()
        composeRule.onNodeWithText("Reset Body Weight?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("80 kg").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Reset").performClick()
        composeRule.onNodeWithText("Reset").performClick()

        composeRule.onNodeWithText("No entries yet.").assertIsDisplayed()
    }

    @Test
    fun `a measurement enabled under manage measurements appears in the tracker`() {
        openTrackerFromHomeMenu()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Manage measurements").performClick()

        composeRule.onNodeWithContentDescription("Show Neck in the body tracker").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Neck").assertIsDisplayed()
    }
}
