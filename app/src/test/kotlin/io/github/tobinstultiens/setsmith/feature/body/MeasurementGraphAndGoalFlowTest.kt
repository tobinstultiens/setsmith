package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTIONS_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTION_POINTS_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTION_SHARE_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTION_TREND_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTION_ZERO_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_RANGE_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_SELECTION_TAG
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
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

    private fun openOptions() {
        composeRule.onNodeWithTag(GRAPH_OPTIONS_TAG).performClick()
        composeRule.waitForIdle()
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

        composeRule.onNodeWithText("1m").performClick()
        composeRule.onNodeWithText("1m").assertIsSelected()
        assertEquals(
            listOf(28L, 21L, 14L, 7L, 0L).map { today.minusDays(it) },
            viewModels.graph.uiState.value.points
                .map { it.date },
        )

        // Tapping a point (here through TalkBack's action for it) shows its value and date.
        composeRule
            .onNodeWithTag(BODY_GRAPH_CHART_TAG)
            .performCustomAccessibilityActionWithLabel("80.5 kg on Dec 2, 2026")
        composeRule.onNodeWithTag(GRAPH_SELECTION_TAG, useUnmergedTree = true).assertTextEquals("80.5 kg (Body Weight)")
        composeRule.onNodeWithText("Dec 2, 2026 · Open day").assertExists()

        // The options are in the menu, the same as for an exercise.
        openOptions()
        composeRule.onNodeWithTag(GRAPH_OPTION_POINTS_TAG).assertIsOn()
        composeRule.onNodeWithTag(GRAPH_OPTION_TREND_TAG).performClick()
        composeRule.waitForIdle()
        openOptions()
        composeRule.onNodeWithTag(GRAPH_OPTION_ZERO_TAG).performClick()
        composeRule.waitForIdle()
        assertEquals(
            GraphOptions(showPoints = true, showTrendLine = true, startAtZero = true),
            runBlocking { settings.graphOptions.first() },
        )
        composeRule.onNodeWithTag(GRAPH_SELECTION_TAG, useUnmergedTree = true).assertTextEquals("80.5 kg (Body Weight)")
    }

    @Config(qualifiers = "w400dp-h1400dp")
    @Test
    fun `the graph has the exercise graph's controls with the measurement in place of the metric`() {
        for (week in 0L..3L) add(today.minusWeeks(3 - week), 85.0 - week * 0.5)
        openBodyWeight()
        composeRule.onNodeWithText("Graph").performClick()

        // The measurement field, the options button and the range row, as on an exercise's graph.
        composeRule.onNodeWithContentDescription("Measurement: Body Weight").assertIsDisplayed()
        composeRule.onNodeWithTag(GRAPH_OPTIONS_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(GRAPH_RANGE_TAG).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Custom range").assertIsDisplayed()
        openOptions()
        // The options, checkable; Share is an exercise graph's action only (the body graph has none to share).
        composeRule.onNodeWithTag(GRAPH_OPTION_TREND_TAG).assertIsOff()
        composeRule.onNodeWithTag(GRAPH_OPTION_SHARE_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(GRAPH_OPTION_TREND_TAG).performClick()
        composeRule.waitForIdle()

        // No point selected: the line says how to select one, and the arrows are off.
        composeRule.onNodeWithText("Tap a point on the chart to select it.").assertExists()
        composeRule.onNodeWithContentDescription("Next point").assertIsNotEnabled()
        // Stepping from the last point goes back along the points, off at both ends.
        composeRule
            .onNodeWithTag(BODY_GRAPH_CHART_TAG)
            .performCustomAccessibilityActionWithLabel("83.5 kg on Dec 2, 2026")
        composeRule.onNodeWithContentDescription("Next point").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Previous point").assertIsEnabled().performClick()
        composeRule.onNodeWithTag(GRAPH_SELECTION_TAG, useUnmergedTree = true).assertTextEquals("84 kg (Body Weight)")
        composeRule.onNodeWithContentDescription("Next point").assertIsEnabled()
        composeRule.onNodeWithContentDescription("Previous point").performClick()
        composeRule.onNodeWithContentDescription("Previous point").performClick()
        composeRule.onNodeWithTag(GRAPH_SELECTION_TAG, useUnmergedTree = true).assertTextEquals("85 kg (Body Weight)")
        composeRule.onNodeWithContentDescription("Previous point").assertIsNotEnabled()
    }

    @Config(qualifiers = "w360dp-h640dp")
    @Test
    fun `the body graph's chart takes the freed height too`() {
        for (week in 0L..3L) add(today.minusWeeks(3 - week), 85.0 - week * 0.5)
        openBodyWeight()
        composeRule.onNodeWithText("Graph").performClick()

        val chart = composeRule.onNodeWithTag(BODY_GRAPH_CHART_TAG).getUnclippedBoundsInRoot()
        assertTrue("the chart is ${chart.height}", chart.height >= 300.dp)
    }

    @Test
    fun `a decrease goal shows the arrow on the latest entry and in the tracker`() {
        add(today.minusDays(1), 82.0)
        add(today, 81.5)
        openBodyWeight()

        composeRule.onNodeWithText("No goal").performClick()
        composeRule.onNodeWithText("Goal of Body Weight").assertIsDisplayed()
        composeRule.onNodeWithText("Decrease").performClick()
        composeRule.onNodeWithContentDescription("Save").performClick()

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
        // It starts at the latest entry, without an error.
        composeRule.onNodeWithText("81.5").assertIsDisplayed()
        composeRule.onNodeWithText("Enter a value above zero.").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Goal value").performTextReplacement("0")
        composeRule.onNodeWithText("Enter a value above zero.").assertIsDisplayed()
        // Save refuses it and the dialog stays.
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Goal of Body Weight").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Goal value").performTextReplacement("80")
        composeRule.onNodeWithText("Enter a value above zero.").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Save").performClick()

        composeRule.onNodeWithText("80 kg").assertIsDisplayed()
        composeRule.onNodeWithText("1.5 kg to go down").assertIsDisplayed()
        // Saved from 81.5 kg, the latest entry then.
        assertEquals(MeasurementGoal.SpecificValue(80.0, start = 81.5), goalOfBodyWeight())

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
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Goal reached").assertIsDisplayed()
    }

    @Test
    fun `a goal set after crossing it shows what is left to go back`() {
        // 85 kg long ago, 75 kg today: a goal of 80 kg to build back up.
        add(today.minusYears(2), 85.0)
        add(today, 75.0)
        openBodyWeight()

        composeRule.onNodeWithText("No goal").performClick()
        composeRule.onNodeWithText("Specific value").performClick()
        composeRule.onNodeWithContentDescription("Goal value").performTextReplacement("80")
        composeRule.onNodeWithContentDescription("Save").performClick()

        composeRule.onNodeWithText("5 kg to go up").assertIsDisplayed()
        composeRule.onNodeWithText("Goal reached").assertDoesNotExist()
        add(today, 80.5)
        composeRule.onNodeWithText("Goal reached").assertIsDisplayed()
    }

    @Test
    fun `without entries the goal value starts empty and its error waits for the user`() {
        openBodyWeight()

        composeRule.onNodeWithText("No goal").performClick()
        composeRule.onNodeWithText("Specific value").performClick()
        composeRule.onNodeWithContentDescription("Goal value").assert(hasText(""))
        composeRule.onNodeWithText("Enter a value above zero.").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Enter a value above zero.").assertIsDisplayed()
        assertEquals(MeasurementGoal.None, goalOfBodyWeight())

        composeRule.onNodeWithContentDescription("Goal value").performTextReplacement("78")
        composeRule.onNodeWithContentDescription("Save").performClick()
        // No entry yet, so no start value: the first entry logged will decide the side.
        assertEquals(MeasurementGoal.SpecificValue(78.0, start = null), goalOfBodyWeight())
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
