package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPEN_DAY_TAG
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The entry form's context line, the History tab and the graph's "all on this date" (issue 97, UI-10). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class BodyHistoryFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()
    private val clock = fixedClock("2026-12-02T07:30:00Z")
    private val viewModels = FakeBodyTrackerViewModels(repository, settings, clock)
    private val waist = 8L

    private fun add(
        measurementId: Long,
        date: LocalDate,
        value: Double,
    ) = runBlocking {
        repository.saveEntry(
            MeasurementEntry(measurementId = measurementId, dateTime = date.atTime(7, 30), value = value),
        )
    }

    private fun open() = composeRule.openBodyTrackerFromHomeMenu(viewModels, settings, clock)

    private fun openWeightEntryScreen() {
        open()
        composeRule.onNodeWithText("Body Weight").performClick()
    }

    @Test
    fun `a new entry shows the last value, how long ago and the difference while typing`() {
        add(1, today.minusDays(10), 82.0)
        add(1, today.minusDays(3), 81.0)
        runBlocking { repository.setGoal(1, MeasurementGoal.Decrease) }
        openWeightEntryScreen()

        composeRule.onNodeWithTag(BODY_ENTRY_CONTEXT_TAG).assert(hasText("Last: 81 kg, 3 days ago"))
        composeRule.onNodeWithText("No change").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Value (kg)").performTextReplacement("79.5")
        composeRule.onNodeWithText("-1.5 kg").assertIsDisplayed()
        composeRule.onNodeWithTag(BODY_ENTRY_CONTEXT_TAG).assert(hasContentDescription("down, towards your goal"))

        composeRule.onNodeWithContentDescription("Value (kg)").performTextReplacement("82")
        composeRule.onNodeWithText("+1 kg").assertIsDisplayed()
        composeRule.onNodeWithTag(BODY_ENTRY_CONTEXT_TAG).assert(hasContentDescription("up, away from your goal"))
    }

    @Test
    fun `the context line is absent for the first entry, but its place is kept`() {
        openWeightEntryScreen()
        composeRule.onNodeWithTag(BODY_ENTRY_CONTEXT_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(BODY_ENTRY_CONTEXT_SLOT_TAG).assertIsDisplayed()
    }

    @Test
    fun `the context line is in pounds`() {
        runBlocking { settings.setUnitSystem(UnitSystem.IMPERIAL) }
        add(1, today.minusDays(1), 81.0)
        openWeightEntryScreen()

        composeRule.onNodeWithTag(BODY_ENTRY_CONTEXT_TAG).assert(hasText("Last: 178.57 lb, yesterday"))
    }

    @Test
    fun `an edited entry shows the entry before it`() {
        add(1, today.minusDays(14), 82.0)
        add(1, today.minusDays(1), 81.0)
        open()
        composeRule.onNodeWithText("History").performClick()
        // The newest entry is first in the list; it is compared with the one 14 days before it.
        composeRule.onNodeWithText("81 kg").performClick()

        composeRule.onNodeWithText("Edit entry").assertIsDisplayed()
        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithTag(BODY_ENTRY_CONTEXT_TAG).assert(hasText("Last: 82 kg, 2 weeks ago"))
        composeRule.onNodeWithText("-1 kg").assertIsDisplayed()
    }

    @Test
    fun `the first entry of a measurement in the history has no change and the others show theirs`() {
        add(1, today.minusDays(14), 82.0)
        add(1, today.minusDays(1), 81.0)
        add(1, today, 81.0)
        open()
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithTag(BODY_HISTORY_FILTER_TAG).performClick()
        composeRule.onNode(hasText("Body Weight") and hasAnyAncestor(isPopup())).performClick()

        composeRule.onNodeWithText("-1 kg").assertIsDisplayed()
        composeRule.onNodeWithText("No change").assertIsDisplayed()
        composeRule.onNodeWithText("+1 kg").assertDoesNotExist()
    }

    private fun seedThreeMeasurements() {
        runBlocking {
            repository.setMeasurementEnabled(waist, true)
            repository.setGoal(1, MeasurementGoal.Decrease)
            repository.setGoal(2, MeasurementGoal.Increase)
        }
        add(1, today.minusDays(21), 82.0)
        add(2, today.minusDays(21), 20.0)
        add(waist, today.minusDays(21), 80.0)
        add(1, today, 81.5)
        add(2, today, 19.5)
        add(waist, today, 82.0)
        runBlocking { repository.setGoal(waist, MeasurementGoal.SpecificValue(85.0)) }
    }

    @Config(qualifiers = "w400dp-h1400dp")
    @Test
    fun `the combined history groups by date, shows each change coloured by its goal and filters`() {
        seedThreeMeasurements()
        open()
        composeRule.onNodeWithText("History").performClick()

        composeRule.onNodeWithText("All measurements").assertIsDisplayed()
        composeRule.onNodeWithText("Wednesday, December 2, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Wednesday, November 11, 2026").assertIsDisplayed()
        // Decrease goal and a fall: towards; increase goal and a fall: away; specific value and a rise to it: towards.
        composeRule
            .onNode(
                hasText("Body Weight") and hasContentDescription("down, towards your goal"),
            ).assertIsDisplayed()
        composeRule
            .onNode(
                hasText("Body Fat") and hasContentDescription("down, away from your goal"),
            ).assertIsDisplayed()
        composeRule.onNode(hasText("Waist") and hasContentDescription("up, towards your goal")).assertIsDisplayed()
        composeRule.onNodeWithText("-0.5 kg").assertIsDisplayed()
        composeRule.onNodeWithText("+2 cm").assertIsDisplayed()

        composeRule.onNodeWithTag(BODY_HISTORY_FILTER_TAG).performClick()
        composeRule.onNode(hasText("Body Fat") and hasAnyAncestor(isPopup())).performClick()

        // The filter shows the choice and the list has its two entries.
        composeRule.onAllNodesWithText("Body Fat").assertCountEquals(3)
        composeRule.onNodeWithText("Body Weight").assertDoesNotExist()
        composeRule.onNodeWithText("Waist").assertDoesNotExist()
        composeRule.onNodeWithText("19.5 %").assertIsDisplayed()
        composeRule.onNodeWithText("20 %").assertIsDisplayed()

        composeRule.onNodeWithTag(BODY_HISTORY_FILTER_TAG).performClick()
        composeRule.onNodeWithText("All measurements").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Waist").assertCountEquals(2)
    }

    @Test
    fun `tapping an entry of the combined history opens it for editing`() {
        add(1, today, 81.5)
        open()
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("81.5 kg").performClick()

        composeRule.onNodeWithText("Edit entry").assertIsDisplayed()
    }

    @Config(qualifiers = "w400dp-h1400dp")
    @Test
    fun `the graph offers all measurements on the date of the selected point`() {
        seedThreeMeasurements()
        open()
        composeRule.onNodeWithText("Graph").performClick()
        composeRule.onNodeWithTag(GRAPH_OPEN_DAY_TAG).assertDoesNotExist()

        composeRule
            .onNodeWithTag(BODY_GRAPH_CHART_TAG)
            .performCustomAccessibilityActionWithLabel("81.5 kg on Dec 2, 2026")
        composeRule.onNodeWithTag(GRAPH_OPEN_DAY_TAG).performScrollTo().performClick()

        composeRule.onNodeWithText("History").assertIsSelected()
        composeRule.onNodeWithText("Date: Dec 2, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Body Weight").assertIsDisplayed()
        composeRule.onNodeWithText("Body Fat").assertIsDisplayed()
        composeRule.onNodeWithText("Waist").assertIsDisplayed()
        composeRule.onNodeWithText("Wednesday, November 11, 2026").assertDoesNotExist()

        composeRule.onNodeWithText("Show all dates").performClick()
        composeRule.onNodeWithText("Wednesday, November 11, 2026").assertIsDisplayed()
    }
}
