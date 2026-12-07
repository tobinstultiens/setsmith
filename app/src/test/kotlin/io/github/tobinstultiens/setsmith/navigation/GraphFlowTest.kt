package io.github.tobinstultiens.setsmith.navigation

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChartLayout
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.training.GRAPH_CHART_TAG
import io.github.tobinstultiens.setsmith.feature.log.training.GRAPH_REPS_TAG
import io.github.tobinstultiens.setsmith.feature.log.training.GraphActions
import io.github.tobinstultiens.setsmith.feature.log.training.GraphFormatter
import io.github.tobinstultiens.setsmith.feature.log.training.GraphTab
import io.github.tobinstultiens.setsmith.feature.log.training.GraphUiState
import io.github.tobinstultiens.setsmith.feature.log.training.GraphViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.HistoryViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.chartSpec
import io.github.tobinstultiens.setsmith.feature.log.training.restTimerTools
import io.github.tobinstultiens.setsmith.shared.GRAPH_METRIC_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_NEXT_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPEN_DAY_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTIONS_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTION_POINTS_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTION_SHARE_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTION_TREND_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_OPTION_ZERO_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_PREVIOUS_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_RANGE_END_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_RANGE_START_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_RANGE_TAG
import io.github.tobinstultiens.setsmith.shared.GRAPH_SELECTION_TAG
import io.github.tobinstultiens.setsmith.shared.dropdownItemTag
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

/**
 * PRG-03 end to end through the real training screen on the fixture dataset: open the Graph tab, see the exercise's
 * default metric, change the metric in the dropdown and the range in the row, switch the options in the menu, tap a
 * point and read its value and date, step along the points, open the day, share the graph as an image, and the empty
 * states (UI-06). Native graphics, because the shared picture is a real bitmap.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h1400dp")
@RunWith(RobolectricTestRunner::class)
class GraphFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository(FixtureDataset.sets)
    private val bench = FixtureDataset.benchPress.copy(defaultGraph = GraphMetric.MAX_WEIGHT)
    private val lonely = Exercise(id = 99, name = "Lonely", categoryId = 1, type = ExerciseType.TIME)
    private val exercises =
        FakeExerciseRepository(
            FixtureDataset.exercises.map { if (it.id == bench.id) bench else it } + lonely,
            sharedWorkouts = workouts,
        )
    private val clock = fixedClock("2026-12-03T12:00:00Z")
    private lateinit var graph: GraphViewModel
    private val navigated = mutableListOf<Any>()

    private fun setContent(exercise: Exercise = bench) {
        val key = TrainingKey(exercise.id, "2026-12-03")
        graph = GraphViewModel(key, SavedStateHandle(), settings, exercises, clock)
        composeRule.setContent {
            SetsmithTheme {
                TrainingRoute(
                    key = key,
                    recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                    onBack = {},
                    onNavigate = { navigated += it },
                    viewModel =
                        remember {
                            TrainingViewModel(
                                key = key,
                                savedState = SavedStateHandle(),
                                settings = settings,
                                workouts = workouts,
                                exercises = exercises,
                                getInitialValues = GetInitialSetValuesUseCase(workouts),
                                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                                supersets = FakeSupersetRepository(workouts),
                                completeSet = completeSetUseCase(workouts, FakeSetAutomation()),
                                restTimerTools = restTimerTools(),
                                addDrop = AddDropUseCase(workouts, settings, FakeSetAutomation()),
                                markDone = MarkPlannedSetDoneUseCase(workouts, settings, FakeSetAutomation()),
                                finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
                                history = FakeExerciseHistoryRepository(workouts),
                            )
                        },
                    historyViewModel = {
                        remember {
                            HistoryViewModel(
                                key = key,
                                savedState = SavedStateHandle(),
                                settings = settings,
                                history = FakeExerciseHistoryRepository(workouts),
                                exercises = exercises,
                                copySets =
                                    CopySetsUseCase(
                                        SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                                    ),
                            )
                        }
                    },
                    graphViewModel = { graph },
                )
            }
        }
        composeRule.onNodeWithText("Graph").performClick()
        composeRule.waitForIdle()
    }

    private fun tapPoint(index: Int) {
        val state = graph.uiState.value
        val spec =
            GraphFormatter(composeRule.activity.resources, Locale.US)
                .chartSpec(state.series!!, state.repCount, state.options)
        val node = composeRule.onNodeWithTag(GRAPH_CHART_TAG)
        val size = node.fetchSemanticsNode().size
        val layout =
            LineChartLayout.forScreen(spec, size.width.toFloat(), size.height.toFloat(), composeRule.density)
        node.performTouchInput { click(layout.position(spec.points[index])) }
        composeRule.waitForIdle()
    }

    private fun assertSelection(text: String) {
        composeRule.onNodeWithTag(GRAPH_SELECTION_TAG, useUnmergedTree = true).assertTextEquals(text)
    }

    private fun assertTouchTarget(tag: String) {
        val touch = composeRule.onNodeWithTag(tag).fetchSemanticsNode().touchBoundsInRoot
        val minimum = with(composeRule.density) { 48.dp.toPx() }
        assertTrue("$tag is ${touch.width} x ${touch.height}", touch.width >= minimum && touch.height >= minimum)
    }

    private fun openMetricMenu() {
        composeRule.onNodeWithTag(GRAPH_METRIC_TAG).performClick()
        composeRule.waitForIdle()
    }

    private fun chooseMetric(label: String) {
        openMetricMenu()
        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, label)).performClick()
        composeRule.waitForIdle()
    }

    private fun openOptions() {
        composeRule.onNodeWithTag(GRAPH_OPTIONS_TAG).performClick()
        composeRule.waitForIdle()
    }

    private fun assertMetric(name: String) {
        composeRule.onNodeWithContentDescription("Graph: $name, change").assertIsDisplayed()
    }

    @Test
    fun `the default graph is shown first and the metric, the range and the options change it`() {
        setContent()

        assertMetric("Max weight")
        composeRule.onNodeWithText("All").assertIsSelected()
        composeRule.onNodeWithTag(GRAPH_CHART_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Tap a point on the chart to select it.").assertIsDisplayed()
        // The separate hint line above the chart and the switches under it are gone.
        composeRule.onNodeWithText("Tap a point to see its value and date.").assertDoesNotExist()
        composeRule.onNodeWithText("Show points").assertDoesNotExist()
        composeRule.onNodeWithText("Share graph").assertDoesNotExist()

        // The point of 24 August: 90 kg, the day's heaviest set.
        tapPoint(3)
        assertSelection("90 kg (90 kg × 3)")
        composeRule.onNodeWithText("Aug 24, 2026 · Open day").assertIsDisplayed()
        // It stays when the same one is tapped again, until another is tapped.
        tapPoint(3)
        assertSelection("90 kg (90 kg × 3)")
        tapPoint(4)
        assertSelection("60 kg (60 kg × 8)")

        chooseMetric("Workout volume")
        assertMetric("Workout volume")
        composeRule.onNodeWithText("Tap a point on the chart to select it.").assertIsDisplayed()
        // Choosing a metric here never touches the exercise's stored default.
        assertEquals(GraphMetric.MAX_WEIGHT, runBlocking { exercises.getExercise(bench.id) }!!.defaultGraph)

        composeRule.onNodeWithText("3m").performClick()
        composeRule.onNodeWithText("3m").assertIsSelected()
        composeRule.onNodeWithText("All").assertIsNotSelected()
        assertEquals(
            9,
            graph.uiState.value.series!!
                .points.size,
        )
        // The last day in range: 30 November, one set of 70 x 16 = 1120.
        tapPoint(8)
        assertSelection("1120 kg (1 set)")
        // The point is still there to be tapped after the options changed.
        openOptions()
        composeRule.onNodeWithTag(GRAPH_OPTION_TREND_TAG).performClick()
        composeRule.waitForIdle()
        tapPoint(0)
        assertSelection("1000 kg (2 sets)")
    }

    @Test
    fun `the dropdown lists exactly the metrics of the type, the current one marked, and switches`() {
        val expected =
            mapOf(
                bench to
                    listOf(
                        "Estimated 1RM",
                        "Max weight",
                        "Workout volume",
                        "Workout reps",
                        "Max reps",
                        "Weight for a rep count",
                        "Rep maxes",
                    ),
                FixtureDataset.run to
                    listOf("Max distance", "Max time", "Max speed", "Max pace", "Total distance", "Total time"),
                lonely to listOf("Max time", "Total time"),
                FixtureDataset.swim to listOf("Max distance", "Total distance"),
            )
        for ((exercise, labels) in expected) {
            assertEquals(labels, GraphMetric.forType(exercise.type).map { labelOf(it) })
        }

        setContent()
        openMetricMenu()
        for (label in expected.getValue(bench)) {
            composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, label)).assertIsDisplayed()
        }
        // No metric of another type is offered, and the current one is the marked one.
        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, "Max distance")).assertDoesNotExist()
        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, "Max weight")).assertIsSelected()
        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, "Estimated 1RM")).assertIsNotSelected()

        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, "Estimated 1RM")).performClick()
        composeRule.waitForIdle()
        assertMetric("Estimated 1RM")
        assertEquals(GraphMetric.ESTIMATED_ONE_REP_MAX, graph.uiState.value.metric)
        // The menu closed.
        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, "Max reps")).assertDoesNotExist()
    }

    private fun labelOf(metric: GraphMetric) =
        GraphFormatter(composeRule.activity.resources, Locale.US).metricLabel(metric)

    @Test
    fun `a time exercise and a distance exercise list their own metrics`() {
        setContent(lonely)
        openMetricMenu()
        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, "Max time")).assertIsDisplayed()
        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, "Total time")).assertIsDisplayed()
        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_METRIC_TAG, "Max weight")).assertDoesNotExist()
        assertEquals(listOf(GraphMetric.MAX_TIME, GraphMetric.TOTAL_TIME), graph.uiState.value.metrics)
    }

    @Test
    fun `weight for a rep count has a rep count dropdown`() {
        setContent()
        composeRule.onNodeWithTag(GRAPH_REPS_TAG).assertDoesNotExist()

        chooseMetric("Weight for a rep count")
        composeRule.onNodeWithTag(GRAPH_REPS_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(GRAPH_REPS_TAG).performClick()
        composeRule.onNodeWithTag(dropdownItemTag(GRAPH_REPS_TAG, "3 reps")).performClick()
        composeRule.waitForIdle()
        assertEquals(3, graph.uiState.value.repCount)
    }

    @Test
    fun `the options menu has checkable points, trend line and zero, and a change is stored`() {
        setContent()

        openOptions()
        // The defaults: points on, the others off.
        composeRule.onNodeWithTag(GRAPH_OPTION_POINTS_TAG).assertIsOn()
        composeRule.onNodeWithTag(GRAPH_OPTION_TREND_TAG).assertIsOff()
        composeRule.onNodeWithTag(GRAPH_OPTION_ZERO_TAG).assertIsOff()
        composeRule.onNodeWithTag(GRAPH_OPTION_SHARE_TAG).assertIsEnabled()
        composeRule.onNodeWithText("Points").assertIsDisplayed()
        composeRule.onNodeWithText("Trend line").assertIsDisplayed()
        composeRule.onNodeWithText("Start y axis at zero").assertIsDisplayed()

        composeRule.onNodeWithTag(GRAPH_OPTION_TREND_TAG).performClick()
        composeRule.waitForIdle()
        assertEquals(GraphOptions(true, true, false), runBlocking { settings.graphOptions.first() })

        openOptions()
        composeRule.onNodeWithTag(GRAPH_OPTION_TREND_TAG).assertIsOn()
        composeRule.onNodeWithTag(GRAPH_OPTION_ZERO_TAG).performClick()
        composeRule.waitForIdle()
        openOptions()
        composeRule.onNodeWithTag(GRAPH_OPTION_POINTS_TAG).performClick()
        composeRule.waitForIdle()
        assertEquals(
            GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true),
            runBlocking { settings.graphOptions.first() },
        )
    }

    @Test
    fun `choices stored before keep working as the checked state of the menu`() {
        runBlocking {
            settings.setGraphOptions(
                GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true),
            )
        }
        setContent()

        openOptions()
        composeRule.onNodeWithTag(GRAPH_OPTION_POINTS_TAG).assertIsOff()
        composeRule.onNodeWithTag(GRAPH_OPTION_TREND_TAG).assertIsOn()
        composeRule.onNodeWithTag(GRAPH_OPTION_ZERO_TAG).assertIsOn()
        val state = graph.uiState.value
        assertTrue(state.options.showTrendLine && state.options.startAtZero && !state.options.showPoints)
    }

    @Test
    fun `the range is one row of equal segments, and a custom range shows its dates under it`() {
        setContent()

        val row = composeRule.onNodeWithTag(GRAPH_RANGE_TAG)
        row.assertIsDisplayed()
        val texts = listOf("1m", "3m", "6m", "1y", "All")
        for (text in texts) composeRule.onNodeWithText(text).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Custom range").assertIsDisplayed().assertIsNotSelected()
        // Equal widths, every segment at least 48 dp high.
        val widths = texts.map { composeRule.onNodeWithText(it).getUnclippedBoundsInRoot().width }
        val custom = composeRule.onNodeWithContentDescription("Custom range").getUnclippedBoundsInRoot()
        assertTrue(
            "widths $widths vs ${custom.width}",
            widths.all { kotlin.math.abs((it - custom.width).value) <= 1.5f },
        )
        assertTrue(custom.height >= 48.dp)
        composeRule.onNodeWithTag(GRAPH_RANGE_START_TAG).assertDoesNotExist()

        composeRule.onNodeWithText("1y").performClick()
        composeRule.onNodeWithText("1y").assertIsSelected()
        assertEquals(GraphRange.ONE_YEAR, graph.uiState.value.range)

        composeRule.onNodeWithContentDescription("Custom range").performClick()
        composeRule.onNodeWithContentDescription("Custom range").assertIsSelected()
        composeRule.onNodeWithText("1y").assertIsNotSelected()
        // Both dates are on one line directly under the row.
        val start = composeRule.onNodeWithTag(GRAPH_RANGE_START_TAG).assertIsDisplayed()
        val end = composeRule.onNodeWithTag(GRAPH_RANGE_END_TAG).assertIsDisplayed()
        start.assertTextEquals("Dec 3, 2026")
        end.assertTextEquals("Dec 3, 2026")
        val rowBounds = row.getUnclippedBoundsInRoot()
        val startBounds = start.getUnclippedBoundsInRoot()
        assertEquals(startBounds.top, end.getUnclippedBoundsInRoot().top)
        assertTrue(startBounds.top >= rowBounds.bottom && startBounds.top - rowBounds.bottom < 8.dp)
        assertTrue(startBounds.height >= 48.dp)

        // A date is changed by tapping it; the picked date is what the graph then uses.
        start.performClick()
        composeRule.onNodeWithText("OK").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        graph.onStartChange(LocalDate.of(2026, 11, 1))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(GRAPH_RANGE_START_TAG).assertTextEquals("Nov 1, 2026")
        assertEquals(LocalDate.of(2026, 11, 1), graph.uiState.value.customStart)
    }

    @Test
    fun `rep maxes show the rep count with the value and the date`() {
        setContent()

        chooseMetric("Rep maxes")
        tapPoint(1)

        assertSelection("90 kg (3 reps)")
        composeRule.onNodeWithText("Aug 24, 2026 · Open day").assertIsDisplayed()
    }

    @Test
    fun `a selected point has previous and next controls, off at the ends and with no point`() {
        setContent()
        // No point selected: both arrows are there and off.
        composeRule.onNodeWithContentDescription("Previous point").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Next point").assertIsNotEnabled()

        // The first point: 70 kg on 3 August.
        tapPoint(0)
        assertSelection("70 kg (70 kg × 5)")
        composeRule.onNodeWithContentDescription("Previous point").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Next point").assertIsEnabled().performClick()
        assertSelection("80 kg (80 kg × 3)")
        composeRule.onNodeWithContentDescription("Previous point").assertIsEnabled()
        composeRule.onNodeWithContentDescription("Previous point").performClick()
        assertSelection("70 kg (70 kg × 5)")

        // The last point: 70 kg on 30 November.
        tapPoint(
            graph.uiState.value.series!!
                .points.lastIndex,
        )
        composeRule.onNodeWithText("Nov 30, 2026 · Open day").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Next point").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Previous point").assertIsEnabled()
        // The arrows are 48 dp targets.
        assertTouchTarget(GRAPH_NEXT_TAG)
        assertTouchTarget(GRAPH_PREVIOUS_TAG)
    }

    @Test
    fun `Open day opens the day of the selected point, also after stepping`() {
        setContent()
        tapPoint(3)
        assertSelection("90 kg (90 kg × 3)")

        composeRule.onNodeWithTag(GRAPH_OPEN_DAY_TAG).performClick()
        assertEquals(listOf<Any>(HomeKey(date = "2026-08-24")), navigated)

        composeRule.onNodeWithContentDescription("Next point").performClick()
        composeRule
            .onNodeWithContentDescription("60 kg, from the set 60 kg × 8, on Aug 29, 2026. Opens that day")
            .performClick()
        assertEquals(HomeKey(date = "2026-08-29"), navigated.last())
    }

    @Test
    fun `on rep maxes the controls step across rep counts and Open day uses the date of the set`() {
        setContent()
        chooseMetric("Rep maxes")
        tapPoint(1)
        assertSelection("90 kg (3 reps)")

        composeRule.onNodeWithContentDescription("Next rep count").performClick()
        assertSelection("90 kg (4 reps)")
        composeRule.onNodeWithTag(GRAPH_OPEN_DAY_TAG).performClick()
        assertEquals(listOf<Any>(HomeKey(date = "2026-10-05")), navigated)

        composeRule.onNodeWithContentDescription("Previous rep count").performClick()
        composeRule.onNodeWithContentDescription("Previous rep count").performClick()
        assertSelection("85 kg (1 rep)")
        composeRule.onNodeWithContentDescription("Previous rep count").assertIsNotEnabled()
    }

    @Config(qualifiers = "w360dp-h640dp")
    @Test
    fun `at 360 by 640 dp the chart is at least 300 dp high and takes the freed height`() {
        setContent()

        val chart = composeRule.onNodeWithTag(GRAPH_CHART_TAG).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("the chart is ${chart.height}", chart.height >= 300.dp)
        // The point line sits right under the chart, still on the screen.
        val line = composeRule.onNodeWithTag(GRAPH_NEXT_TAG).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(line.top >= chart.bottom)
        // The range row is above the chart and the metric field above the range row.
        val range = composeRule.onNodeWithTag(GRAPH_RANGE_TAG).getUnclippedBoundsInRoot()
        assertTrue(range.bottom <= chart.top)
        assertTrue(composeRule.onNodeWithTag(GRAPH_METRIC_TAG).getUnclippedBoundsInRoot().bottom <= range.top)
        // The metric field fills the width next to the options button.
        val field = composeRule.onNodeWithTag(GRAPH_METRIC_TAG).getUnclippedBoundsInRoot()
        val options = composeRule.onNodeWithTag(GRAPH_OPTIONS_TAG).getUnclippedBoundsInRoot()
        assertTouchTarget(GRAPH_OPTIONS_TAG)
        assertTrue("field $field options $options", options.left >= field.right)
        assertTrue(field.width > 240.dp)
    }

    @Test
    fun `sharing hands an image with a content address of the graph provider to the share sheet`() {
        setContent()

        openOptions()
        composeRule.onNodeWithTag(GRAPH_OPTION_SHARE_TAG).performClick()
        composeRule.waitUntil(
            timeoutMillis = 10_000,
        ) { shadowOf(composeRule.activity).peekNextStartedActivity() != null }

        val chooser = shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/png", send.type)
        @Suppress("DEPRECATION")
        val uri = send.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)!!
        assertEquals("content", uri.scheme)
        assertEquals("${composeRule.activity.packageName}.graphshare", uri.authority)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(uri, send.clipData!!.getItemAt(0).uri)

        // The one fixed file in the cache is a PNG, and the request was cleared once it was handed over.
        val file = File(File(composeRule.activity.cacheDir, "shared_graphs"), "graph.png")
        assertTrue(file.length() > 1000)
        assertEquals(listOf(0x89, 0x50, 0x4E, 0x47), file.readBytes().take(4).map { it.toInt() and 0xFF })
        assertNull(graph.uiState.value.shareRequest)
    }

    @Test
    fun `an exercise that was never logged says so`() {
        setContent(lonely)

        composeRule
            .onNodeWithText(
                "Nothing logged for this exercise yet, so there is nothing to draw.",
            ).assertIsDisplayed()
        composeRule.onNodeWithTag(GRAPH_CHART_TAG).assertDoesNotExist()
        openOptions()
        composeRule.onNodeWithTag(GRAPH_OPTION_SHARE_TAG).assertIsNotEnabled()
    }

    @Test
    fun `a range without points says so, also an inverted custom range`() {
        setContent()

        composeRule.onNodeWithContentDescription("Custom range").performClick()
        composeRule.onNodeWithText("No data for this metric in this range.").assertIsDisplayed()
        graph.onStartChange(LocalDate.of(2026, 12, 4))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("The first date is after the last date, so no data is drawn.").assertIsDisplayed()
    }

    @Test
    fun `a type without metrics says so`() {
        composeRule.setContent {
            SetsmithTheme { GraphTab(GraphUiState(isLoading = false, metrics = emptyList()), GraphActions()) }
        }

        composeRule.onNodeWithText("There is no graph for this type of exercise.").assertIsDisplayed()
    }
}
