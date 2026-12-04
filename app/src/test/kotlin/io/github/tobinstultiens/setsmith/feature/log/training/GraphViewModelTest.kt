package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphUnit
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

/** The Graph tab's state over the fixture dataset, whose graph series were worked out by hand (`FixtureGraphs`). */
@OptIn(ExperimentalCoroutinesApi::class)
class GraphViewModelTest {
    private val settings = FakeSettingsRepository()
    private val bench = FixtureDataset.benchPress
    private val today = LocalDate.of(2026, 12, 3)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun repository(vararg replaced: Exercise) =
        FakeExerciseRepository(
            FixtureDataset.exercises.map { exercise -> replaced.firstOrNull { it.id == exercise.id } ?: exercise },
            FixtureDataset.sets,
        )

    private fun TestScope.viewModel(
        exercise: Exercise = bench,
        savedState: SavedStateHandle = SavedStateHandle(),
        exercises: FakeExerciseRepository = repository(),
    ): GraphViewModel {
        val viewModel =
            GraphViewModel(TrainingKey(exercise.id, today.toString()), savedState, settings, exercises, clock)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun GraphViewModel.state() = uiState.value

    private fun GraphViewModel.values() = state().series!!.points.map { it.value }

    @Test
    fun `the first metric of the type is shown first when there is no default graph`() =
        runTest {
            val state = viewModel().state()

            assertFalse(state.isLoading)
            assertEquals("Bench press", state.exerciseName)
            assertEquals(GraphMetric.forType(ExerciseType.WEIGHT_AND_REPS), state.metrics)
            assertEquals(GraphMetric.ESTIMATED_ONE_REP_MAX, state.metric)
            assertEquals(GraphRange.ALL, state.range)
            assertEquals(16, state.series!!.points.size)
            assertEquals(GraphUnit.KILOGRAMS, state.series!!.unit)
        }

    @Test
    fun `the exercise's default graph is shown first, and a default that does not apply is ignored`() =
        runTest {
            val withDefault = bench.copy(defaultGraph = GraphMetric.WORKOUT_VOLUME)
            assertEquals(
                GraphMetric.WORKOUT_VOLUME,
                viewModel(withDefault, exercises = repository(withDefault)).state().metric,
            )

            val stale = bench.copy(defaultGraph = GraphMetric.MAX_PACE)
            assertEquals(
                GraphMetric.ESTIMATED_ONE_REP_MAX,
                viewModel(stale, exercises = repository(stale)).state().metric,
            )
        }

    @Test
    fun `choosing another metric does not change the stored default graph`() =
        runTest {
            val withDefault = bench.copy(defaultGraph = GraphMetric.MAX_WEIGHT)
            val exercises = repository(withDefault)
            val viewModel = viewModel(withDefault, exercises = exercises)

            viewModel.onMetricChange(GraphMetric.WORKOUT_REPS)

            assertEquals(GraphMetric.WORKOUT_REPS, viewModel.state().metric)
            assertEquals(listOf(21.0, 8.0, 9.0), viewModel.values().take(3))
            assertEquals(GraphMetric.MAX_WEIGHT, exercises.getExercise(bench.id)!!.defaultGraph)
        }

    @Test
    fun `each range keeps the points inside it, counted back from today`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMetricChange(GraphMetric.MAX_WEIGHT)

            viewModel.onRangeChange(GraphRange.ONE_MONTH)
            // 3 November to 3 December.
            assertEquals(DateSpan(LocalDate.of(2026, 11, 3), today), viewModel.state().span)
            assertEquals(listOf(85.0, 62.5, 70.0, 70.0), viewModel.values())

            viewModel.onRangeChange(GraphRange.THREE_MONTHS)
            assertEquals(DateSpan(LocalDate.of(2026, 9, 3), today), viewModel.state().span)
            assertEquals(listOf(50.0, 72.5, 85.0, 90.0, 40.0, 85.0, 62.5, 70.0, 70.0), viewModel.values())

            viewModel.onRangeChange(GraphRange.SIX_MONTHS)
            assertEquals(16, viewModel.values().size)
            viewModel.onRangeChange(GraphRange.ONE_YEAR)
            assertEquals(16, viewModel.values().size)
            viewModel.onRangeChange(GraphRange.ALL)
            assertEquals(DateSpan.Unbounded, viewModel.state().span)
            assertEquals(16, viewModel.values().size)
        }

    @Test
    fun `the custom range starts as today, takes both edges, and an inverted one is empty`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMetricChange(GraphMetric.MAX_WEIGHT)

            viewModel.onRangeChange(GraphRange.CUSTOM)
            assertEquals(today, viewModel.state().customStart)
            assertEquals(today, viewModel.state().customEnd)
            assertTrue(
                viewModel
                    .state()
                    .series!!
                    .points
                    .isEmpty(),
            )

            viewModel.onStartChange(LocalDate.of(2026, 8, 29))
            viewModel.onEndChange(LocalDate.of(2026, 8, 31))
            assertEquals(listOf(60.0, 55.0, 65.0), viewModel.values())

            viewModel.onStartChange(LocalDate.of(2026, 9, 1))
            assertTrue(viewModel.state().isRangeInverted)
            assertTrue(
                viewModel
                    .state()
                    .series!!
                    .points
                    .isEmpty(),
            )
        }

    @Test
    fun `the rep count starts at the most frequent one and weight for reps follows the chosen count`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMetricChange(GraphMetric.WEIGHT_FOR_REPS)

            // 5 and 8 reps are the most frequent (five sets each); the lower one wins.
            assertEquals(5, viewModel.state().repCount)
            assertEquals(listOf(70.0, 70.0, 65.0, 72.5), viewModel.values())

            viewModel.onRepCountChange(8)
            assertEquals(listOf(60.0, 62.5, 60.0, 55.0), viewModel.values())
            viewModel.onRepCountChange(40)
            assertEquals(15, viewModel.state().repCount)
        }

    @Test
    fun `rep maxes are limited to the range and drawn by rep count`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMetricChange(GraphMetric.REP_MAXES)
            assertEquals(
                listOf(1.0, 3.0, 4.0, 5.0, 8.0, 9.0, 10.0),
                viewModel
                    .state()
                    .series!!
                    .points
                    .map { it.x },
            )

            viewModel.onRangeChange(GraphRange.CUSTOM)
            viewModel.onStartChange(LocalDate.of(2026, 9, 1))
            viewModel.onEndChange(LocalDate.of(2026, 9, 30))
            assertEquals(listOf(85.0, 72.5, 50.0), viewModel.values())
        }

    @Test
    fun `the options are stored, shown, and the same for every exercise`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(
                GraphOptions(showPoints = true, showTrendLine = false, startAtZero = false),
                viewModel.state().options,
            )

            viewModel.onOptionsChange(GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true))

            val expected = GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true)
            assertEquals(expected, viewModel.state().options)
            assertEquals(expected, viewModel(FixtureDataset.run).state().options)
        }

    @Test
    fun `a tapped point stays until another point or the background is tapped`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMetricChange(GraphMetric.MAX_WEIGHT)

            viewModel.onPointSelect(3)
            val selected = viewModel.state().selected!!
            assertEquals(LocalDate.of(2026, 8, 24), selected.date)
            assertEquals(90.0, selected.value, 0.0)
            assertEquals(3, viewModel.state().selectedIndex)

            viewModel.onPointSelect(3)
            assertEquals(3, viewModel.state().selectedIndex)
            viewModel.onPointSelect(5)
            assertEquals(55.0, viewModel.state().selected!!.value, 0.0)
            viewModel.onPointSelect(null)
            assertNull(viewModel.state().selected)
        }

    @Test
    fun `previous and next step to the neighbouring point and stop at both ends`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMetricChange(GraphMetric.MAX_WEIGHT)
            val last =
                viewModel
                    .state()
                    .series!!
                    .points.lastIndex

            viewModel.onPointSelect(3)
            viewModel.onPointStep(1)
            assertEquals(4, viewModel.state().selectedIndex)
            assertEquals(LocalDate.of(2026, 8, 29), viewModel.state().selected!!.date)
            viewModel.onPointStep(-1)
            viewModel.onPointStep(-1)
            assertEquals(2, viewModel.state().selectedIndex)

            viewModel.onPointSelect(0)
            viewModel.onPointStep(-1)
            assertEquals(0, viewModel.state().selectedIndex)
            viewModel.onPointSelect(last)
            viewModel.onPointStep(1)
            assertEquals(last, viewModel.state().selectedIndex)
        }

    @Test
    fun `stepping without a selected point selects nothing`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onPointStep(1)
            viewModel.onPointStep(-1)

            assertNull(viewModel.state().selected)
        }

    @Test
    fun `on rep maxes the steps go across the rep counts and keep the date of the set behind each`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMetricChange(GraphMetric.REP_MAXES)
            val points = viewModel.state().series!!.points

            // Rep counts 1, 3, 4, 5, ...: the first point is 85 kg for one rep, lifted on 17 August.
            viewModel.onPointSelect(0)
            assertEquals(1.0, viewModel.state().selected!!.x, 0.0)
            viewModel.onPointStep(1)
            val third = viewModel.state().selected!!
            assertEquals(3.0, third.x, 0.0)
            assertEquals(LocalDate.of(2026, 8, 24), third.date)
            viewModel.onPointStep(1)
            assertEquals(4.0, viewModel.state().selected!!.x, 0.0)
            assertEquals(LocalDate.of(2026, 10, 5), viewModel.state().selected!!.date)
            viewModel.onPointStep(-1)
            viewModel.onPointStep(-1)
            viewModel.onPointStep(-1)
            assertEquals(0, viewModel.state().selectedIndex)
            viewModel.onPointSelect(points.lastIndex)
            viewModel.onPointStep(1)
            assertEquals(points.lastIndex, viewModel.state().selectedIndex)
        }

    @Test
    fun `the point stepped to survives the app being killed`() =
        runTest {
            val first = SavedStateHandle()
            val viewModel = viewModel(savedState = first)
            viewModel.onMetricChange(GraphMetric.MAX_WEIGHT)
            viewModel.onPointSelect(2)
            viewModel.onPointStep(1)

            val restored = viewModel(savedState = SavedStateHandle(first.keys().associateWith { first.get<Any?>(it) }))

            assertEquals(3, restored.state().selectedIndex)
        }

    @Test
    fun `changing the metric, the range or the rep count forgets the tapped point`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPointSelect(2)
            viewModel.onMetricChange(GraphMetric.MAX_WEIGHT)
            assertNull(viewModel.state().selected)
            viewModel.onPointSelect(2)
            viewModel.onRangeChange(GraphRange.SIX_MONTHS)
            assertNull(viewModel.state().selected)
            viewModel.onPointSelect(2)
            viewModel.onRepCountChange(3)
            assertNull(viewModel.state().selected)
        }

    @Test
    fun `an exercise in pounds in a metric app is drawn in pounds`() =
        runTest {
            val viewModel = viewModel(FixtureDataset.squat)
            viewModel.onMetricChange(GraphMetric.MAX_WEIGHT)

            val state = viewModel.state()
            assertEquals(GraphUnit.POUNDS, state.series!!.unit)
            assertEquals(listOf(205.0, 225.0, 245.0, 135.0, 255.0, 225.0), viewModel.values())
            viewModel.onPointSelect(4)
            assertEquals(255.0, viewModel.state().selected!!.value, 0.0)
        }

    @Test
    fun `a pace graph is marked lower is better and a distance graph follows the latest set's unit`() =
        runTest {
            val viewModel = viewModel(FixtureDataset.run)
            assertEquals(GraphMetric.MAX_DISTANCE, viewModel.state().metric)
            assertEquals(GraphUnit.METRES, viewModel.state().series!!.unit)

            viewModel.onMetricChange(GraphMetric.MAX_PACE)
            assertTrue(viewModel.state().series!!.lowerIsBetter)
            assertEquals(GraphUnit.PACE_PER_KILOMETRE, viewModel.state().series!!.unit)
        }

    @Test
    fun `an imperial app draws speed of a run in miles`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val viewModel = viewModel(FixtureDataset.run)
            viewModel.onMetricChange(GraphMetric.MAX_SPEED)

            assertEquals(GraphUnit.MILES_PER_HOUR, viewModel.state().series!!.unit)
        }

    @Test
    fun `an exercise without sets says so and has no points`() =
        runTest {
            val lonely = Exercise(id = 99, name = "Lonely", categoryId = 1, type = ExerciseType.TIME)
            val exercises = FakeExerciseRepository(FixtureDataset.exercises + lonely, FixtureDataset.sets)
            val state = viewModel(lonely, exercises = exercises).state()

            assertFalse(state.hasSets)
            assertEquals(GraphMetric.MAX_TIME, state.metric)
            assertTrue(state.series!!.points.isEmpty())
        }

    @Test
    fun `sharing holds the graph as shown until the Route has handed it over`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMetricChange(GraphMetric.MAX_WEIGHT)
            viewModel.onRangeChange(GraphRange.THREE_MONTHS)
            viewModel.onOptionsChange(GraphOptions(showPoints = true, showTrendLine = true, startAtZero = false))

            viewModel.onShareClick()

            val request = viewModel.state().shareRequest!!
            assertEquals("Bench press", request.exerciseName)
            assertEquals(GraphMetric.MAX_WEIGHT, request.metric)
            assertEquals(LocalDate.of(2026, 9, 3), request.from)
            assertEquals(today, request.to)
            assertEquals(9, request.series.points.size)
            assertTrue(request.options.showTrendLine)

            viewModel.onRangeChange(GraphRange.ONE_MONTH)
            assertEquals(
                9,
                viewModel
                    .state()
                    .shareRequest!!
                    .series.points.size,
            )

            viewModel.onShareRequestShown()
            assertNull(viewModel.state().shareRequest)
        }

    @Test
    fun `sharing an empty graph does nothing and an open range is dated by its first and last point`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onRangeChange(GraphRange.CUSTOM)
            viewModel.onShareClick()
            assertNull(viewModel.state().shareRequest)

            viewModel.onRangeChange(GraphRange.ALL)
            viewModel.onShareClick()
            val request = viewModel.state().shareRequest
            assertNotNull(request)
            assertEquals(LocalDate.of(2026, 8, 3), request!!.from)
            assertEquals(LocalDate.of(2026, 11, 30), request.to)
        }

    @Test
    fun `the choices and the tapped point are restored from the saved state`() =
        runTest {
            val saved = SavedStateHandle()
            val first = viewModel(savedState = saved)
            first.onMetricChange(GraphMetric.WEIGHT_FOR_REPS)
            first.onRepCountChange(8)
            first.onRangeChange(GraphRange.CUSTOM)
            first.onStartChange(LocalDate.of(2026, 8, 1))
            first.onEndChange(LocalDate.of(2026, 9, 1))
            first.onPointSelect(1)

            val restored = viewModel(savedState = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))

            val state = restored.state()
            assertEquals(GraphMetric.WEIGHT_FOR_REPS, state.metric)
            assertEquals(8, state.repCount)
            assertEquals(GraphRange.CUSTOM, state.range)
            assertEquals(LocalDate.of(2026, 8, 1), state.customStart)
            assertEquals(LocalDate.of(2026, 9, 1), state.customEnd)
            assertEquals(LocalDate.of(2026, 8, 17), state.selected!!.date)
            assertEquals(62.5, state.selected!!.value, 0.0)
        }
}
