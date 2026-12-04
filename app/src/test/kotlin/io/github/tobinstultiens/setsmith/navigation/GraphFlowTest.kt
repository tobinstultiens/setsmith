package io.github.tobinstultiens.setsmith.navigation

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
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
import io.github.tobinstultiens.setsmith.core.domain.usecase.CompleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChartLayout
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.training.GRAPH_CHART_TAG
import io.github.tobinstultiens.setsmith.feature.log.training.GRAPH_SELECTION_TAG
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

/**
 * PRG-03 end to end through the real training screen on the fixture dataset: open the Graph tab, see the exercise's
 * default metric, change the metric and the range, switch the options, tap a point and read its value and date,
 * share the graph as an image, and the empty states. Native graphics, because the shared picture is a real bitmap.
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
                                completeSet = CompleteSetUseCase(workouts, FakeSetAutomation()),
                                restTimerTools = restTimerTools(),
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
        composeRule.onNodeWithTag(GRAPH_SELECTION_TAG).assertTextEquals(text)
    }

    @Test
    fun `the default graph is shown first and the metric, the range and the options change it`() {
        setContent()

        composeRule.onNodeWithText("Max weight").assertIsSelected()
        composeRule.onNodeWithText("Estimated 1RM").assertIsNotSelected()
        composeRule.onNodeWithText("All").assertIsSelected()
        composeRule.onNodeWithTag(GRAPH_CHART_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Tap a point to see its value and date.").assertIsDisplayed()

        // The point of 24 August: 90 kg, the day's heaviest set.
        tapPoint(3)
        assertSelection("90 kg on Aug 24, 2026")
        // It stays when the same one is tapped again, until another is tapped.
        tapPoint(3)
        assertSelection("90 kg on Aug 24, 2026")
        tapPoint(4)
        assertSelection("60 kg on Aug 29, 2026")

        composeRule.onNodeWithText("Workout volume").performClick()
        composeRule.onNodeWithText("Workout volume").assertIsSelected()
        composeRule.onNodeWithText("Max weight").assertIsNotSelected()
        composeRule.onNodeWithText("Tap a point to see its value and date.").assertIsDisplayed()
        // Choosing a metric here never touches the exercise's stored default.
        assertEquals(GraphMetric.MAX_WEIGHT, runBlocking { exercises.getExercise(bench.id) }!!.defaultGraph)

        composeRule.onNodeWithText("3 months").performClick()
        composeRule.onNodeWithText("3 months").assertIsSelected()
        assertEquals(
            9,
            graph.uiState.value.series!!
                .points.size,
        )
        // The last day in range: 30 November, 70 x 16 twice = 1120.
        tapPoint(8)
        assertSelection("1120 kg on Nov 30, 2026")

        composeRule.onNodeWithText("Trend line").performClick()
        composeRule.onNodeWithText("Start the y-axis at zero").performClick()
        composeRule.onNodeWithText("Show points").performClick()
        composeRule.waitForIdle()
        assertEquals(
            GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true),
            runBlocking { settings.graphOptions.first() },
        )
        // The point is still there to be tapped with the options changed.
        tapPoint(0)
        assertSelection("1000 kg on Sep 7, 2026")
    }

    @Test
    fun `rep maxes show the rep count with the value and the date`() {
        setContent()

        composeRule.onNodeWithText("Rep maxes").performScrollTo().performClick()
        tapPoint(1)

        assertSelection("90 kg for 3 reps, lifted on Aug 24, 2026")
    }

    @Test
    fun `a selected point has previous and next controls, off at the ends`() {
        setContent()
        composeRule.onNodeWithContentDescription("Previous point").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Next point").assertDoesNotExist()

        // The first point: 70 kg on 3 August.
        tapPoint(0)
        assertSelection("70 kg on Aug 3, 2026")
        composeRule.onNodeWithContentDescription("Previous point").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Next point").assertIsEnabled().performClick()
        assertSelection("80 kg on Aug 10, 2026")
        composeRule.onNodeWithContentDescription("Previous point").assertIsEnabled()
        composeRule.onNodeWithContentDescription("Previous point").performClick()
        assertSelection("70 kg on Aug 3, 2026")

        // The last point: 70 kg on 30 November.
        tapPoint(
            graph.uiState.value.series!!
                .points.lastIndex,
        )
        assertSelection("70 kg on Nov 30, 2026")
        composeRule.onNodeWithContentDescription("Next point").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Previous point").assertIsEnabled()
    }

    @Test
    fun `Go to day opens the day of the selected point, also after stepping`() {
        setContent()
        tapPoint(3)
        assertSelection("90 kg on Aug 24, 2026")

        composeRule.onNodeWithContentDescription("Go to day Aug 24, 2026 on the home screen").performClick()
        assertEquals(listOf<Any>(HomeKey(date = "2026-08-24")), navigated)

        composeRule.onNodeWithContentDescription("Next point").performClick()
        composeRule.onNodeWithContentDescription("Go to day Aug 29, 2026 on the home screen").performClick()
        assertEquals(HomeKey(date = "2026-08-29"), navigated.last())
    }

    @Test
    fun `on rep maxes the controls step across rep counts and Go to day uses the date of the set`() {
        setContent()
        composeRule.onNodeWithText("Rep maxes").performScrollTo().performClick()
        tapPoint(1)
        assertSelection("90 kg for 3 reps, lifted on Aug 24, 2026")

        composeRule.onNodeWithContentDescription("Next rep count").performClick()
        assertSelection("90 kg for 4 reps, lifted on Oct 5, 2026")
        composeRule.onNodeWithContentDescription("Go to day Oct 5, 2026 on the home screen").performClick()
        assertEquals(listOf<Any>(HomeKey(date = "2026-10-05")), navigated)

        composeRule.onNodeWithContentDescription("Previous rep count").performClick()
        composeRule.onNodeWithContentDescription("Previous rep count").performClick()
        assertSelection("85 kg for 1 rep, lifted on Aug 17, 2026")
        composeRule.onNodeWithContentDescription("Previous rep count").assertIsNotEnabled()
    }

    @Test
    fun `sharing hands an image with a content address of the graph provider to the share sheet`() {
        setContent()

        composeRule.onNodeWithText("Share graph").performClick()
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
        composeRule.onNodeWithText("Share graph").assertIsNotEnabled()
    }

    @Test
    fun `a range without points says so, also an inverted custom range`() {
        setContent()

        composeRule.onNodeWithText("Custom").performClick()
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
