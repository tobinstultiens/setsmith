package io.github.tobinstultiens.setsmith.feature.progress.statistics

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseStatistics
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The statistics tab on its own: what it shows for several exercise types, units, panels and empty states. */
@Config(qualifiers = "w400dp-h1200dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class StatisticsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clicked = mutableListOf<StatisticKind>()
    private val wentTo = mutableListOf<LocalDate>()

    private fun stateOf(
        exercise: Exercise,
        weightSystem: UnitSystem,
        panel: StatisticKind? = null,
    ): StatisticsUiState {
        val statistics =
            ExerciseStatistics.of(exercise.type, FixtureDataset.setsOf(exercise), DateSpan.Unbounded, UnitSystem.METRIC)
        return StatisticsUiState(
            isLoading = false,
            exerciseType = exercise.type,
            weightSystem = weightSystem,
            period = StatisticsPeriodKind.ALL_TIME,
            statistics = statistics,
            panel = panel?.let { StatisticPanel(it, statistics!!.best(it)!!) },
        )
    }

    private fun show(
        state: StatisticsUiState,
        themeMode: ThemeMode = ThemeMode.LIGHT,
    ) {
        composeRule.setContent {
            SetsmithTheme(themeMode) { Screen(state) }
        }
    }

    @Composable
    private fun Screen(state: StatisticsUiState) {
        StatisticsTab(
            state = state,
            onPeriodChange = {},
            onStartChange = {},
            onEndChange = {},
            onStatisticClick = { clicked += it },
            onPanelDismiss = {},
            onGoToDay = { wentTo += it },
        )
    }

    private fun lines(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeRule
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return results.single()
    }

    @Config(qualifiers = "w360dp-h640dp")
    @Test
    fun `the six periods are listed in full at 360 dp, none clipped or wrapped`() {
        show(stateOf(FixtureDataset.benchPress, UnitSystem.METRIC).copy(periods = StatisticsPeriodKind.entries))

        composeRule.onNodeWithTag(PERIOD_SELECTOR_TAG).performClick()

        for (name in listOf("This workout", "Week", "Month", "Year", "All time", "Custom")) {
            composeRule.onNode(hasText(name) and hasAnyAncestor(isPopup())).assertIsDisplayed()
        }
        assertFalse(lines("This workout").hasVisualOverflow)
        assertEquals(1, lines("This workout").lineCount)
    }

    @Test
    fun `choosing a period in the list reports it`() {
        val chosen = mutableListOf<StatisticsPeriodKind>()
        composeRule.setContent {
            SetsmithTheme {
                StatisticsTab(
                    state = stateOf(FixtureDataset.benchPress, UnitSystem.METRIC),
                    onPeriodChange = { chosen += it },
                    onStartChange = {},
                    onEndChange = {},
                    onStatisticClick = {},
                    onPanelDismiss = {},
                    onGoToDay = {},
                )
            }
        }

        composeRule.onNodeWithTag(PERIOD_SELECTOR_TAG).performClick()
        composeRule.onNode(hasText("Month") and hasAnyAncestor(isPopup())).performClick()

        assertEquals(listOf(StatisticsPeriodKind.MONTH), chosen)
    }

    @Test
    fun `an exercise in pounds shows pounds, whatever the app uses`() {
        show(stateOf(FixtureDataset.squat, UnitSystem.IMPERIAL, panel = StatisticKind.MAX_WEIGHT))

        // The numbers are kilograms underneath: 135 x 10 + ... = 8400 lb of volume, 255 x 3 is the heaviest set.
        composeRule.onNodeWithText("8400 lb").assertIsDisplayed()
        composeRule.onNodeWithText("1350 lb").assertIsDisplayed()
        composeRule.onNodeWithText("270.01 lb").assertIsDisplayed()
        composeRule.onNodeWithText("Set: 255 lb × 3").assertIsDisplayed()
        composeRule.onNodeWithText("Date: Oct 6, 2026").assertIsDisplayed()
    }

    @Test
    fun `a weight only exercise has a total weight and a max weight and nothing about reps`() {
        show(stateOf(FixtureDataset.shrugs, UnitSystem.METRIC))

        composeRule.onNodeWithText("Total weight").assertIsDisplayed()
        composeRule.onNodeWithText("340 kg").assertIsDisplayed()
        composeRule.onNodeWithText("120 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Reps").assertDoesNotExist()
        composeRule.onNodeWithText("Volume").assertDoesNotExist()
        composeRule.onNodeWithText("Max reps").assertDoesNotExist()
        composeRule.onNodeWithText("Best estimated 1RM").assertDoesNotExist()
    }

    @Test
    fun `a time only exercise has a total time and a max time`() {
        show(stateOf(FixtureDataset.plank, UnitSystem.METRIC))

        composeRule.onNodeWithText("Total time").assertIsDisplayed()
        composeRule.onNodeWithText("6:30").assertIsDisplayed()
        composeRule.onNodeWithText("2:00").assertIsDisplayed()
        composeRule.onNodeWithText("Total distance").assertDoesNotExist()
        composeRule.onNodeWithText("Max speed").assertDoesNotExist()
    }

    @Test
    fun `a distance and weight exercise shows both totals and its set in the row format`() {
        show(stateOf(FixtureDataset.farmerWalk, UnitSystem.METRIC, panel = StatisticKind.MAX_DISTANCE))

        composeRule.onNodeWithText("315 kg").assertIsDisplayed()
        composeRule.onNodeWithText("345 m").assertIsDisplayed()
        composeRule.onNodeWithText("Set: 45 kg × 100 m").assertIsDisplayed()
    }

    @Test
    fun `tapping a max asks for its set, a value without a set cannot be tapped`() {
        show(stateOf(FixtureDataset.benchPress, UnitSystem.METRIC))

        composeRule.onNodeWithText("Max weight").performClick()
        composeRule.onNodeWithText("Best estimated 1RM").performClick()

        assertEquals(listOf(StatisticKind.MAX_WEIGHT, StatisticKind.BEST_ONE_REP_MAX), clicked)
    }

    @Test
    fun `the panel behind a value offers Go to day for the date of its set, next to Close`() {
        val state = stateOf(FixtureDataset.benchPress, UnitSystem.METRIC, panel = StatisticKind.MAX_WEIGHT)
        show(state)

        composeRule.onNodeWithText("Close").assertIsDisplayed()
        composeRule.onNodeWithText("Go to day").assertIsDisplayed().performClick()

        // The earliest of the two 90 kg sets, 24 August.
        assertEquals(listOf(LocalDate.of(2026, 8, 24)), wentTo)
        assertEquals(
            state.panel!!
                .best.set.date,
            wentTo.single(),
        )
    }

    @Test
    fun `without an open panel there is no Go to day`() {
        show(stateOf(FixtureDataset.benchPress, UnitSystem.METRIC))

        composeRule.onNodeWithText("Go to day").assertDoesNotExist()
    }

    @Test
    fun `a bodyweight exercise has no max weight to open`() {
        val bodyweight = FixtureDataset.benchPress
        val sets = FixtureDataset.benchSets.filter { it.id == 14L }
        val statistics = ExerciseStatistics.of(bodyweight.type, sets, DateSpan.Unbounded, UnitSystem.METRIC)
        show(
            StatisticsUiState(
                isLoading = false,
                weightSystem = UnitSystem.METRIC,
                statistics = statistics,
            ),
        )

        composeRule.onNodeWithText("Max weight").performClick()

        // Max weight, volume and the estimate need a weight above zero; the set only counts as a set and as reps.
        assertEquals(emptyList<StatisticKind>(), clicked)
        // The total reps and the max reps are 12; the max weight, the max set volume and the estimate are dashes.
        composeRule.onAllNodesWithText("12").assertCountEquals(2)
        composeRule.onAllNodesWithText("-").assertCountEquals(3)
    }

    @Test
    fun `an empty period shows the empty state and the dates it covers`() {
        show(
            StatisticsUiState(
                isLoading = false,
                period = StatisticsPeriodKind.WORKOUT,
                span = DateSpan(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 1)),
            ),
        )

        composeRule.onNodeWithText("No sets in this period.").assertIsDisplayed()
        composeRule.onNodeWithText("Sep 1, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Workouts").assertDoesNotExist()
    }

    @Test
    fun `a custom range that starts after it ends says so`() {
        val start = LocalDate.of(2026, 9, 2)
        val end = LocalDate.of(2026, 9, 1)
        show(
            StatisticsUiState(
                isLoading = false,
                period = StatisticsPeriodKind.CUSTOM,
                span = DateSpan(start, end),
                start = start,
                end = end,
            ),
        )

        composeRule.onNodeWithText("The first date is after the last date, so no sets are counted.").assertIsDisplayed()
        composeRule.onNodeWithText("Sep 2, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Sep 1, 2026").assertIsDisplayed()
    }

    @Test
    fun `the screen reads in dark theme as well`() {
        show(stateOf(FixtureDataset.run, UnitSystem.METRIC, panel = StatisticKind.BEST_PACE), ThemeMode.DARK)

        composeRule.onNodeWithText("5:00 min/km").assertIsDisplayed()
        composeRule.onNodeWithText("Set: 1600 m · 8:00").assertIsDisplayed()
    }
}
