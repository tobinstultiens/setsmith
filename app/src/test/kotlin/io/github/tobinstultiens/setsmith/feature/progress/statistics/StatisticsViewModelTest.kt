package io.github.tobinstultiens.setsmith.feature.progress.statistics

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.PaceUnit
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureStatistics
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.navigation.StatisticsKey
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

/** The statistics screen's state over the fixture dataset, whose statistics were worked out by hand. */
@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModelTest {
    private val settings = FakeSettingsRepository()
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises, FixtureDataset.sets)
    private val today = LocalDate.of(2026, 12, 3)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exerciseId: Long = FixtureDataset.benchPress.id,
        day: LocalDate = FixtureStatistics.ANCHOR,
        savedState: SavedStateHandle = SavedStateHandle(),
        repository: FakeExerciseRepository = exercises,
    ): StatisticsViewModel {
        val viewModel =
            StatisticsViewModel(StatisticsKey(exerciseId, day.toString()), savedState, settings, repository, clock)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun StatisticsViewModel.state() = uiState.value

    @Test
    fun `all time is the first period and covers every set`() =
        runTest {
            val state = viewModel().state()

            assertFalse(state.isLoading)
            assertEquals("Bench press", state.exerciseName)
            assertEquals(StatisticsPeriodKind.ALL_TIME, state.period)
            assertEquals(DateSpan.Unbounded, state.span)
            assertEquals(FixtureStatistics.allTime.getValue(1).sets, state.statistics!!.sets)
            assertEquals(10675.0, state.statistics!!.volumeKg!!, 0.0)
        }

    @Test
    fun `this workout is the day the screen is open on`() =
        runTest {
            val viewModel = viewModel(day = LocalDate.of(2026, 9, 7))

            viewModel.onPeriodChange(StatisticsPeriodKind.WORKOUT)

            val state = viewModel.state()
            assertEquals(DateSpan(LocalDate.of(2026, 9, 7), LocalDate.of(2026, 9, 7)), state.span)
            assertEquals(2, state.statistics!!.sets)
            assertEquals(1000.0, state.statistics!!.volumeKg!!, 0.0)
            assertEquals(
                9L,
                state.statistics!!
                    .maxWeight!!
                    .set.id,
            )
        }

    @Test
    fun `without a workout day there is no this workout period and the other periods are relative to today`() =
        runTest {
            val viewModel =
                StatisticsViewModel(
                    StatisticsKey(FixtureDataset.benchPress.id, null),
                    SavedStateHandle(),
                    settings,
                    exercises,
                    clock,
                )
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))

            assertFalse(StatisticsPeriodKind.WORKOUT in viewModel.state().periods)
            assertEquals(StatisticsPeriodKind.entries.size - 1, viewModel.state().periods.size)

            viewModel.onPeriodChange(StatisticsPeriodKind.MONTH)
            assertEquals(
                DateSpan(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)),
                viewModel.state().span,
            )
        }

    @Test
    fun `a saved this workout period falls back to all time when there is no workout day`() =
        runTest {
            val saved = SavedStateHandle(mapOf("statisticsPeriod" to StatisticsPeriodKind.WORKOUT.name))
            val viewModel =
                StatisticsViewModel(
                    StatisticsKey(FixtureDataset.benchPress.id, null),
                    saved,
                    settings,
                    exercises,
                    clock,
                )
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))

            assertEquals(StatisticsPeriodKind.ALL_TIME, viewModel.state().period)
        }

    @Test
    fun `the week follows the week start of the settings`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPeriodChange(StatisticsPeriodKind.WEEK)

            for (
            (weekStart, span, sets) in
            listOf(
                Triple(WeekStart.MONDAY, DateSpan(LocalDate.of(2026, 8, 31), LocalDate.of(2026, 9, 6)), 2),
                Triple(WeekStart.SUNDAY, DateSpan(LocalDate.of(2026, 8, 30), LocalDate.of(2026, 9, 5)), 3),
                Triple(WeekStart.SATURDAY, DateSpan(LocalDate.of(2026, 8, 29), LocalDate.of(2026, 9, 4)), 4),
            )
            ) {
                settings.setWeekStart(weekStart)
                assertEquals("$weekStart", span, viewModel.state().span)
                assertEquals("$weekStart", sets, viewModel.state().statistics!!.sets)
            }
        }

    @Test
    fun `month and year are the calendar month and year of the day`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onPeriodChange(StatisticsPeriodKind.MONTH)
            assertEquals(DateSpan(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)), viewModel.state().span)
            assertEquals(4, viewModel.state().statistics!!.sets)
            assertEquals(1702.5, viewModel.state().statistics!!.volumeKg!!, 0.0)

            viewModel.onPeriodChange(StatisticsPeriodKind.YEAR)
            assertEquals(DateSpan(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)), viewModel.state().span)
            assertEquals(24, viewModel.state().statistics!!.sets)
        }

    @Test
    fun `a custom range starts as today to today and takes the dates picked, both ends included`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onPeriodChange(StatisticsPeriodKind.CUSTOM)
            assertEquals(DateSpan(today, today), viewModel.state().span)
            assertNull(viewModel.state().statistics)

            viewModel.onStartChange(LocalDate.of(2026, 8, 30))
            viewModel.onEndChange(LocalDate.of(2026, 8, 31))

            val state = viewModel.state()
            assertEquals(LocalDate.of(2026, 8, 30), state.start)
            assertEquals(LocalDate.of(2026, 8, 31), state.end)
            assertEquals(3, state.statistics!!.sets)
            assertEquals(1090.0, state.statistics!!.volumeKg!!, 0.0)
        }

    @Test
    fun `a range that starts after it ends has no statistics and says so`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPeriodChange(StatisticsPeriodKind.CUSTOM)

            viewModel.onStartChange(LocalDate.of(2026, 9, 1))
            viewModel.onEndChange(LocalDate.of(2026, 8, 1))

            assertTrue(viewModel.state().span.isInverted)
            assertNull(viewModel.state().statistics)
        }

    @Test
    fun `dates in the saved state that cannot be read are left open`() =
        runTest {
            val savedState =
                SavedStateHandle(
                    mapOf(
                        "statisticsPeriod" to "CUSTOM",
                        "statisticsStart" to "not a date",
                        "statisticsEnd" to "2026-08-31",
                    ),
                )

            val state = viewModel(savedState = savedState).state()

            assertNull(state.start)
            assertEquals(DateSpan(null, LocalDate.of(2026, 8, 31)), state.span)
            assertEquals(StatisticsPeriodKind.CUSTOM, state.period)
        }

    @Test
    fun `an unknown period in the saved state falls back to all time`() =
        runTest {
            val state = viewModel(savedState = SavedStateHandle(mapOf("statisticsPeriod" to "DECADE"))).state()

            assertEquals(StatisticsPeriodKind.ALL_TIME, state.period)
        }

    @Test
    fun `tapping a max shows the set behind it, tapping it again hides it`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onStatisticClick(StatisticKind.MAX_WEIGHT)
            assertEquals(StatisticKind.MAX_WEIGHT, viewModel.state().panel!!.kind)
            // Max weight 90 kg was lifted in set 8 (3 reps, 08-24) and set 13: the earlier one is behind it.
            assertEquals(
                8L,
                viewModel
                    .state()
                    .panel!!
                    .best.set.id,
            )
            assertEquals(
                LocalDate.of(2026, 8, 24),
                viewModel
                    .state()
                    .panel!!
                    .best.set.date,
            )

            viewModel.onStatisticClick(StatisticKind.BEST_ONE_REP_MAX)
            assertEquals(
                19L,
                viewModel
                    .state()
                    .panel!!
                    .best.set.id,
            )

            viewModel.onStatisticClick(StatisticKind.BEST_ONE_REP_MAX)
            assertNull(viewModel.state().panel)
        }

    @Test
    fun `the panel closes with its button and when the period changes`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onStatisticClick(StatisticKind.MAX_REPS)
            viewModel.onPanelDismiss()
            assertNull(viewModel.state().panel)

            viewModel.onStatisticClick(StatisticKind.MAX_REPS)
            viewModel.onPeriodChange(StatisticsPeriodKind.YEAR)
            assertNull(viewModel.state().panel)
        }

    @Test
    fun `a panel whose value the new period does not have is not shown`() =
        runTest {
            val savedState = SavedStateHandle(mapOf("statisticsPeriod" to "WORKOUT", "statisticsPanel" to "MAX_WEIGHT"))

            // No bench press set on 1 September: nothing to show a set of.
            assertNull(viewModel(savedState = savedState).state().panel)
        }

    @Test
    fun `a distance and time exercise has the speed and pace of the sets, in the unit of the latest set`() =
        runTest {
            val viewModel = viewModel(exerciseId = FixtureDataset.run.id)
            viewModel.onPeriodChange(StatisticsPeriodKind.CUSTOM)
            viewModel.onStartChange(LocalDate.of(2026, 8, 30))
            viewModel.onEndChange(LocalDate.of(2026, 8, 31))

            val stats = viewModel.state().statistics!!

            assertEquals(PaceUnit.MILE, stats.paceUnit)
            assertEquals(DistanceUnit.MILES, stats.distanceUnit)
            assertEquals(7.46, stats.maxSpeed!!.value, 0.0)
            assertEquals(483.0, stats.bestPace!!.value, 0.0)

            viewModel.onStatisticClick(StatisticKind.BEST_PACE)
            assertEquals(
                305L,
                viewModel
                    .state()
                    .panel!!
                    .best.set.id,
            )
        }

    @Test
    fun `the unit system of the app decides the speed unit of a set entered in metres`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val viewModel = viewModel(exerciseId = FixtureDataset.run.id)

            assertEquals(PaceUnit.MILE, viewModel.state().statistics!!.paceUnit)
            assertEquals(
                7.46,
                viewModel
                    .state()
                    .statistics!!
                    .maxSpeed!!
                    .value,
                0.0,
            )

            settings.setUnitSystem(UnitSystem.METRIC)
            assertEquals(PaceUnit.KILOMETRE, viewModel.state().statistics!!.paceUnit)
            assertEquals(
                12.0,
                viewModel
                    .state()
                    .statistics!!
                    .maxSpeed!!
                    .value,
                0.0,
            )
        }

    @Test
    fun `an exercise in pounds is shown in pounds in a metric app, its numbers stay kilograms`() =
        runTest {
            settings.setUnitSystem(UnitSystem.METRIC)
            val viewModel = viewModel(exerciseId = FixtureDataset.squat.id)

            assertEquals(UnitSystem.IMPERIAL, viewModel.state().weightSystem)
            assertEquals(
                122.4758,
                viewModel
                    .state()
                    .statistics!!
                    .bestOneRepMax!!
                    .value,
                0.0001,
            )
        }

    @Test
    fun `an exercise in kilograms is shown in kilograms in an imperial app`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val kilograms = FixtureDataset.benchPress.copy(weightUnit = ExerciseWeightUnit.KILOGRAMS)
            val repository = FakeExerciseRepository(listOf(kilograms), FixtureDataset.benchSets)

            assertEquals(UnitSystem.METRIC, viewModel(repository = repository).state().weightSystem)
            assertEquals(UnitSystem.IMPERIAL, viewModel(repository = exercises).state().weightSystem)
        }

    @Test
    fun `an exercise that was never logged has no statistics`() =
        runTest {
            val neverLogged = Exercise(id = 99, name = "Curl", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
            val repository = FakeExerciseRepository(listOf(neverLogged))

            val state = viewModel(exerciseId = 99, repository = repository).state()

            assertFalse(state.isLoading)
            assertEquals("Curl", state.exerciseName)
            assertNull(state.statistics)
        }

    @Test
    fun `the period, the range and the open panel come back from the saved state`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.onPeriodChange(StatisticsPeriodKind.CUSTOM)
            first.onStartChange(LocalDate.of(2026, 8, 30))
            first.onEndChange(LocalDate.of(2026, 8, 31))
            first.onStatisticClick(StatisticKind.MAX_SET_VOLUME)

            val restored = viewModel(savedState = savedState).state()

            assertEquals(StatisticsPeriodKind.CUSTOM, restored.period)
            assertEquals(DateSpan(LocalDate.of(2026, 8, 30), LocalDate.of(2026, 8, 31)), restored.span)
            assertEquals(StatisticKind.MAX_SET_VOLUME, restored.panel!!.kind)
            assertEquals(
                30L,
                restored.panel!!
                    .best.set.id,
            )
            assertNotNull(restored.statistics)
        }

    @Test
    fun `every period of the fixture shows the hand worked statistics through the screen state`() =
        runTest {
            for (case in FixtureStatistics.cases.filter { it.exerciseId in setOf(1L, 3L, 4L, 7L) }) {
                settings.setWeekStart(case.weekStart)
                settings.setUnitSystem(case.system)
                val savedState = SavedStateHandle(mapOf("statisticsPeriod" to case.kind.name))
                case.custom.start?.let { savedState["statisticsStart"] = it.toString() }
                case.custom.end?.let { savedState["statisticsEnd"] = it.toString() }

                val stats = viewModel(case.exerciseId, case.day, savedState).state().statistics

                assertEquals(case.name, case.expected?.sets, stats?.sets)
                assertEquals(case.name, case.expected?.workouts, stats?.workouts)
                assertEquals(case.name, case.expected?.maxWeight?.setId, stats?.maxWeight?.set?.id)
                assertEquals(case.name, case.expected?.maxDistance?.setId, stats?.maxDistance?.set?.id)
                assertEquals(case.name, case.expected?.maxSpeed?.setId, stats?.maxSpeed?.set?.id)
            }
        }
}
