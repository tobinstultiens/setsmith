package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** A measurement's graph and goal (BDY-02), through the app's navigation with fake repositories. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class MeasurementGraphAndGoalFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()
    private val clock = fixedClock("2026-12-02T07:30:00Z")
    private val viewModels = FakeBodyTrackerViewModels(repository, settings, clock)

    private fun add(
        date: LocalDate,
        value: Double,
    ) = runBlocking {
        repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = date.atTime(7, 30), value = value))
    }

    private fun openBodyWeight() {
        composeRule.openBodyTrackerFromHomeMenu(viewModels, settings, clock)
        composeRule.onNodeWithText("Body Weight").performClick()
    }

    @Test
    fun `the graph opens from the measurement, and its range and options change what it draws`() {
        // Ten weekly weigh-ins, the last today.
        for (week in 0L..9L) add(today.minusWeeks(9 - week), 85.0 - week * 0.5)
        openBodyWeight()

        composeRule.onNodeWithText("Graph").performClick()
        composeRule.onNodeWithText("All").assertIsSelected()
        composeRule.onNodeWithTag(BODY_GRAPH_CHART_TAG).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Graph of Body Weight").assertIsDisplayed()
        composeRule.onNodeWithText("Goal").assertIsDisplayed()
        composeRule.onNodeWithText("No goal").assertIsDisplayed()
        assertEquals(10, viewModels.graph.uiState.value.points.size)

        composeRule.onNodeWithText("1 month").performClick()
        composeRule.onNodeWithText("1 month").assertIsSelected()
        assertEquals(
            listOf(28L, 21L, 14L, 7L, 0L).map { today.minusDays(it) },
            viewModels.graph.uiState.value.points
                .map { it.date },
        )

        // Tapping a point (here through TalkBack's action for it) shows its value and date.
        composeRule
            .onNodeWithTag(BODY_GRAPH_CHART_TAG)
            .performCustomAccessibilityActionWithLabel("80.5 kg on Dec 2, 2026")
        composeRule.onNodeWithTag(BODY_GRAPH_SELECTION_TAG).assertTextEquals("80.5 kg on Dec 2, 2026")

        composeRule.onNodeWithText("Trend line").performScrollTo().performClick()
        composeRule.onNodeWithText("Start the y-axis at zero").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(
            GraphOptions(showPoints = true, showTrendLine = true, startAtZero = true),
            runBlocking { settings.graphOptions.first() },
        )
        composeRule.onNodeWithTag(BODY_GRAPH_SELECTION_TAG).assertTextEquals("80.5 kg on Dec 2, 2026")
    }

    @Test
    fun `a decrease goal shows the arrow on the latest entry and in the tracker`() {
        add(today.minusDays(1), 82.0)
        add(today, 81.5)
        openBodyWeight()

        composeRule.onNodeWithText("No goal").performClick()
        composeRule.onNodeWithText("Goal of Body Weight").assertIsDisplayed()
        composeRule.onNodeWithText("Decrease").performClick()
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithText("Decrease").assertIsDisplayed()
        composeRule.onNode(hasContentDescription("down, towards your goal")).assertIsDisplayed()
        assertEquals(MeasurementGoal.Decrease, goalOfBodyWeight())

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNode(hasContentDescription("down, towards your goal")).assertIsDisplayed()

        add(today, 83.0)
        composeRule.onNode(hasContentDescription("up, away from your goal")).assertIsDisplayed()
    }

    @Test
    fun `a specific value shows what is left, draws the goal line and says when it is reached`() {
        add(today.minusDays(7), 82.0)
        add(today, 81.5)
        openBodyWeight()

        composeRule.onNodeWithText("No goal").performClick()
        composeRule.onNodeWithText("Specific value").performClick()
        composeRule.onNodeWithContentDescription("Goal value").performTextReplacement("0")
        composeRule.onNodeWithText("Enter a value above zero.").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Goal value").performTextReplacement("80")
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithText("80 kg").assertIsDisplayed()
        composeRule.onNodeWithText("1.5 kg to go down").assertIsDisplayed()
        assertEquals(MeasurementGoal.SpecificValue(80.0), goalOfBodyWeight())

        composeRule.onNodeWithText("Graph").performClick()
        composeRule
            .onNodeWithContentDescription("Graph of Body Weight, with the goal line at 80 kg")
            .assertIsDisplayed()
        composeRule
            .onNodeWithTag(BODY_GRAPH_GOAL_TAG)
            .assert(hasText("80 kg, 1.5 kg to go down"))
        assertEquals(80.0, viewModels.graph.uiState.value.goalLine!!, 0.0)

        add(today, 79.8)
        composeRule.onNodeWithTag(BODY_GRAPH_GOAL_TAG).assert(hasText("80 kg, goal reached"))
    }

    private fun goalOfBodyWeight() =
        runBlocking {
            repository
                .observeMeasurements()
                .first()
                .first { it.id == 1L }
                .goal
        }
}
