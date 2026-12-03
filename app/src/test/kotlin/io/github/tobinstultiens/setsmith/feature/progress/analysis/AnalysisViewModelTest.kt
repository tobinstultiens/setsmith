package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownFigures
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.fixture.BreakdownCase
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureAnalysis
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetWorkoutDurationsUseCase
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The analysis screen's state over the fixture dataset, whose figures were worked out by hand. */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModelTest {
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository(FixtureDataset.sets)
    private val times = FakeWorkoutTimeRepository(workouts)
    private val categories = FakeCategoryRepository(FixtureAnalysis.categories)
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises, sharedWorkouts = workouts)

    // Tuesday 1 September 2026: the month is September, the week 31 August to 6 September.
    private val clock = fixedClock("2026-09-01T12:00:00Z")

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): AnalysisViewModel {
        val viewModel =
            AnalysisViewModel(
                savedState,
                settings,
                categories,
                exercises,
                workouts,
                workouts,
                GetWorkoutDurationsUseCase(times),
                clock,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun AnalysisViewModel.breakdown() = uiState.value.breakdown

    private fun assertFigures(
        message: String,
        expected: BreakdownFigures,
        actual: BreakdownFigures?,
    ) {
        assertEquals("$message: workouts", expected.workouts, actual?.workouts)
        assertEquals("$message: sets", expected.sets, actual?.sets)
        assertEquals("$message: reps", expected.reps, actual?.reps)
        assertEquals("$message: volume", expected.volumeKg, actual!!.volumeKg, 1e-9)
    }

    private fun AnalysisViewModel.assertMatches(case: BreakdownCase) {
        val state = breakdown()
        assertFigures("${case.name}, total", case.total!!, state.total)
        assertEquals(case.name, case.categories.keys.sorted(), state.rows.map { it.id }.sorted())
        state.rows.forEach { row ->
            val expected = case.categories.getValue(row.id)
            assertFigures("${case.name}, ${row.name}", expected.figures, row.figures)
            expected.shares?.let { assertEquals("${case.name}, ${row.name}", it, row.shares) }
        }
    }

    @Test
    fun `it starts on the breakdown of the month of today, with each category's colour and name`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals(AnalysisView.BREAKDOWN, state.view)
            assertEquals(StatisticsPeriodKind.MONTH, state.breakdown.period)
            assertFigures("September", BreakdownFigures(12, 17, 226, 2314.85), state.breakdown.total)
            assertEquals(listOf("Strength", "Cardio"), state.breakdown.rows.map { it.name })
            assertEquals(
                listOf(
                    FixtureAnalysis.strength.color,
                    FixtureAnalysis.cardio.color,
                ),
                state.breakdown.rows.map {
                    it.color
                },
            )
            assertFalse(state.breakdown.hasNext)
            assertFalse(state.canGoUp)
        }

    @Test
    fun `a week, a month, a year and a custom range give the hand-worked figures`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPeriodChange(StatisticsPeriodKind.WEEK)
            viewModel.assertMatches(FixtureAnalysis.weekMondayStart)

            viewModel.onPeriodChange(StatisticsPeriodKind.YEAR)
            viewModel.assertMatches(FixtureAnalysis.year2026)

            viewModel.onPeriodChange(StatisticsPeriodKind.CUSTOM)
            viewModel.onStartChange(LocalDate.of(2026, 10, 6))
            viewModel.onEndChange(LocalDate.of(2026, 10, 14))
            viewModel.assertMatches(FixtureAnalysis.customOctober)
            assertEquals(LocalDate.of(2026, 10, 6), viewModel.breakdown().start)
            assertTrue(viewModel.breakdown().children.isEmpty())
        }

    @Test
    fun `the week follows the week start of the settings and crosses two months`() =
        runTest {
            settings.setWeekStart(WeekStart.SATURDAY)
            val viewModel = viewModel()
            viewModel.onPeriodChange(StatisticsPeriodKind.WEEK)

            viewModel.assertMatches(FixtureAnalysis.weekSaturdayStart)
        }

    @Test
    fun `the previous and next arrows step through the periods and stop at the one holding today`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onStep(-1)
            viewModel.assertMatches(FixtureAnalysis.monthAugust)
            assertTrue(viewModel.breakdown().hasNext)

            viewModel.onStep(1)
            assertFalse(viewModel.breakdown().hasNext)

            viewModel.onStep(-2)
            assertNull(viewModel.breakdown().total)
            assertTrue(viewModel.breakdown().rows.isEmpty())
        }

    @Test
    fun `a category opens into its exercises with the category as the total, and back leaves it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onStep(-1)
            viewModel.onCategoryOpen(FixtureAnalysis.strength.id)

            val state = viewModel.uiState.value
            assertEquals("Strength", state.breakdown.openCategory?.name)
            assertTrue(state.canGoUp)
            val expected = FixtureAnalysis.monthAugust.exercises.getValue(FixtureAnalysis.strength.id)
            assertEquals(
                expected.keys.sorted(),
                state.breakdown.rows
                    .map { it.id }
                    .sorted(),
            )
            state.breakdown.rows.forEach {
                assertFigures(it.name, expected.getValue(it.id).figures, it.figures)
                assertEquals(it.name, expected.getValue(it.id).shares, it.shares)
                assertEquals(FixtureAnalysis.strength.color, it.color)
            }
            assertFigures(
                "Strength",
                FixtureAnalysis.monthAugust.categories
                    .getValue(1)
                    .figures,
                state.breakdown.total,
            )

            viewModel.onUp()
            assertNull(viewModel.breakdown().openCategory)
            assertFalse(viewModel.uiState.value.canGoUp)
            assertEquals(2, viewModel.breakdown().rows.size)
        }

    @Test
    fun `the rows are ordered by the chosen figure`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPeriodChange(StatisticsPeriodKind.YEAR)
            assertEquals(listOf(1L, 2L), viewModel.breakdown().rows.map { it.id })

            viewModel.onMetricChange(BreakdownMetric.REPS)
            assertEquals(BreakdownMetric.REPS, viewModel.breakdown().metric)
            assertEquals(listOf(2L, 1L), viewModel.breakdown().rows.map { it.id })
        }

    @Test
    fun `a year drills into a month and the month into a week, and back goes up one level at a time`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPeriodChange(StatisticsPeriodKind.YEAR)
            val months = viewModel.breakdown().children
            assertEquals(12, months.size)
            months.zip(FixtureAnalysis.months2026).forEach { (month, expected) ->
                assertFigures("${month.span}", expected, month.figures)
            }

            viewModel.onChildOpen(months[7])
            assertEquals(StatisticsPeriodKind.MONTH, viewModel.breakdown().period)
            viewModel.assertMatches(FixtureAnalysis.monthAugust)
            assertTrue(viewModel.uiState.value.canGoUp)
            val weeks = viewModel.breakdown().children
            assertEquals(FixtureAnalysis.augustWeeks.map { it.first }, weeks.map { it.span })
            weeks.zip(FixtureAnalysis.augustWeeks).forEach { (week, expected) ->
                assertFigures("${week.span}", expected.second, week.figures)
            }

            viewModel.onChildOpen(weeks.last())
            assertEquals(StatisticsPeriodKind.WEEK, viewModel.breakdown().period)
            viewModel.assertMatches(FixtureAnalysis.weekMondayStart)
            assertTrue(viewModel.breakdown().children.isEmpty())

            viewModel.onUp()
            assertEquals(StatisticsPeriodKind.MONTH, viewModel.breakdown().period)
            viewModel.assertMatches(FixtureAnalysis.monthAugust)
            viewModel.onUp()
            assertEquals(StatisticsPeriodKind.YEAR, viewModel.breakdown().period)
            viewModel.assertMatches(FixtureAnalysis.year2026)
            assertFalse(viewModel.uiState.value.canGoUp)
        }

    @Test
    fun `a week that has days in two months shows its whole seven days from either month`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onStep(-1)
            val lastWeekOfAugust = viewModel.breakdown().children.last()
            viewModel.onChildOpen(lastWeekOfAugust)
            val fromAugust = viewModel.breakdown().total
            viewModel.onUp()
            viewModel.onStep(1)
            val firstWeekOfSeptember = viewModel.breakdown().children.first()
            viewModel.onChildOpen(firstWeekOfSeptember)

            assertEquals(lastWeekOfAugust.span, firstWeekOfSeptember.span)
            assertEquals(fromAugust, viewModel.breakdown().total)
            assertFigures("31 August to 6 September", FixtureAnalysis.weekMondayStart.total!!, fromAugust)
        }

    @Test
    fun `the figures are shown in pounds in an imperial app, and the numbers stay kilograms`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val viewModel = viewModel()

            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.weightSystem)
            assertEquals(2314.85, viewModel.breakdown().total!!.volumeKg, 1e-9)
        }

    @Test
    fun `a custom range that is back to front has no sets, and a fixed one has its figures`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPeriodChange(StatisticsPeriodKind.CUSTOM)
            viewModel.onStartChange(LocalDate.of(2026, 9, 6))
            viewModel.onEndChange(LocalDate.of(2026, 9, 1))
            assertNull(viewModel.breakdown().total)
            assertTrue(viewModel.breakdown().span.isInverted)

            viewModel.onStartChange(LocalDate.of(2026, 11, 1))
            viewModel.onEndChange(LocalDate.of(2026, 11, 30))
            assertFigures("November", BreakdownFigures(11, 13, 135, 4287.5), viewModel.breakdown().total)
        }

    @Test
    fun `the yearly comparison starts with last year and this year and every month of the fixture`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onViewChange(AnalysisView.YEARLY)

            val yearly = viewModel.uiState.value.yearly
            assertEquals(AnalysisView.YEARLY, viewModel.uiState.value.view)
            assertEquals(listOf(2025, 2026), yearly.years)
            assertEquals(listOf(2026, 2025), yearly.availableYears)
            val comparison = yearly.comparison!!
            assertEquals(listOf(2025, 2026), comparison.years.map { it.year })
            assertTrue(comparison.years[0].months.all { it.isEmpty })
            comparison.years[1].months.zip(FixtureAnalysis.months2026).forEachIndexed { index, (actual, expected) ->
                assertFigures("month ${index + 1}", expected, actual)
            }
        }

    @Test
    fun `the yearly comparison is limited to a category or an exercise`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onViewChange(AnalysisView.YEARLY)

            viewModel.onYearlyCategoryChange(FixtureAnalysis.cardio.id)
            assertEquals(
                listOf(
                    "Run",
                    "Broad jumps",
                    "Jumping jacks",
                    "Swim",
                ).sorted(),
                viewModel.uiState.value.yearly.exercises
                    .map {
                        it.name
                    }.sorted(),
            )
            val cardio =
                viewModel.uiState.value.yearly.comparison!!
                    .years[1]
                    .months
            cardio.zip(FixtureAnalysis.cardioMonths2026).forEach { (a, e) -> assertFigures("cardio", e, a) }

            viewModel.onYearlyCategoryChange(FixtureAnalysis.strength.id)
            viewModel.onYearlyExerciseChange(FixtureDataset.benchPress.id)
            val yearly = viewModel.uiState.value.yearly
            assertEquals(FixtureDataset.benchPress.id, yearly.exerciseId)
            yearly.comparison!!.years[1].months.zip(FixtureAnalysis.benchMonths2026).forEach { (a, e) ->
                assertFigures("bench press", e, a)
            }

            viewModel.onYearlyCategoryChange(FixtureAnalysis.cardio.id)
            assertNull(viewModel.uiState.value.yearly.exerciseId)
        }

    @Test
    fun `an exercise of another category than the chosen one is ignored`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onViewChange(AnalysisView.YEARLY)
            viewModel.onYearlyCategoryChange(FixtureAnalysis.cardio.id)
            viewModel.onYearlyExerciseChange(FixtureDataset.benchPress.id)

            val yearly = viewModel.uiState.value.yearly
            assertNull(yearly.exerciseId)
            yearly.comparison!!.years[1].months.zip(FixtureAnalysis.cardioMonths2026).forEach { (a, e) ->
                assertFigures("cardio", e, a)
            }
        }

    @Test
    fun `years are ticked and unticked, at least one stays and the metric is chosen`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onViewChange(AnalysisView.YEARLY)

            viewModel.onYearToggle(2024)
            assertEquals(listOf(2024, 2025, 2026), viewModel.uiState.value.yearly.years)
            assertEquals(listOf(2026, 2025, 2024), viewModel.uiState.value.yearly.availableYears)
            viewModel.onYearToggle(2025)
            viewModel.onYearToggle(2024)
            viewModel.onYearToggle(2026)
            assertEquals(listOf(2026), viewModel.uiState.value.yearly.years)

            viewModel.onYearlyMetricChange(BreakdownMetric.VOLUME)
            assertEquals(BreakdownMetric.VOLUME, viewModel.uiState.value.yearly.metric)
        }

    @Test
    fun `years without a set are an empty comparison`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onViewChange(AnalysisView.YEARLY)
            viewModel.onYearToggle(2024)
            viewModel.onYearToggle(2026)
            viewModel.onYearToggle(2025)

            assertEquals(listOf(2024), viewModel.uiState.value.yearly.years)
            assertTrue(
                viewModel.uiState.value.yearly.comparison!!
                    .isEmpty,
            )
        }

    private fun finished(
        date: LocalDate,
        seconds: Long,
    ): WorkoutTime {
        val start = date.atTime(10, 0).toInstant(ZoneOffset.UTC)
        return WorkoutTime(
            date,
            TimePoint(start, ZoneOffset.UTC),
            TimePoint(start.plusSeconds(seconds), ZoneOffset.UTC),
        )
    }

    private fun storeTimes(durations: List<WorkoutDuration>) {
        durations.forEach { times.put(finished(it.date, it.duration.seconds)) }
    }

    @Test
    fun `the duration graph has one point per finished workout time and their average`() =
        runTest {
            storeTimes(FixtureAnalysis.durations)
            // A timer that still runs has no duration yet and stays out, also of the average.
            times.put(
                WorkoutTime(LocalDate.of(2026, 9, 1), TimePoint(Instant.parse("2026-09-01T10:00:00Z"), ZoneOffset.UTC)),
            )
            val viewModel = viewModel()
            viewModel.onViewChange(AnalysisView.DURATION)

            val duration = viewModel.uiState.value.duration
            assertEquals(GraphRange.ALL, duration.range)
            val series = duration.series!!
            assertEquals(FixtureAnalysis.durations.map { it.date }, series.points.map { it.date })
            assertEquals(FixtureAnalysis.DURATIONS_AVERAGE_SECONDS, series.averageSeconds)
        }

    @Test
    fun `the duration range limits the points and the average, and a tapped point is kept`() =
        runTest {
            storeTimes(FixtureAnalysis.durations)
            val viewModel = viewModel()
            viewModel.onViewChange(AnalysisView.DURATION)

            // One month back from 1 September is 1 August: three workouts of 60, 75 and 45 minutes.
            viewModel.onRangeChange(GraphRange.ONE_MONTH)
            assertEquals(
                3,
                viewModel.uiState.value.duration.series!!
                    .points.size,
            )
            assertEquals(
                3600L,
                viewModel.uiState.value.duration.series!!
                    .averageSeconds,
            )

            viewModel.onPointSelect(1)
            assertEquals(1, viewModel.uiState.value.duration.selectedIndex)
            viewModel.onPointSelect(null)
            assertNull(viewModel.uiState.value.duration.selectedIndex)

            viewModel.onRangeChange(GraphRange.CUSTOM)
            viewModel.onDurationStartChange(LocalDate.of(2026, 9, 1))
            viewModel.onDurationEndChange(LocalDate.of(2026, 9, 30))
            assertEquals(
                listOf(5400L, 3600L),
                viewModel.uiState.value.duration.series!!
                    .points
                    .map { it.seconds },
            )
            assertEquals(
                4500L,
                viewModel.uiState.value.duration.series!!
                    .averageSeconds,
            )
        }

    @Test
    fun `no finished time, or only a running timer, is an empty duration graph`() =
        runTest {
            times.put(
                WorkoutTime(LocalDate.of(2026, 9, 1), TimePoint(Instant.parse("2026-09-01T10:00:00Z"), ZoneOffset.UTC)),
            )
            val viewModel = viewModel()
            viewModel.onViewChange(AnalysisView.DURATION)

            assertNull(viewModel.uiState.value.duration.series)
        }

    @Test
    fun `the choices of every view survive the screen being recreated with the same saved state`() =
        runTest {
            storeTimes(FixtureAnalysis.durations)
            val saved = SavedStateHandle()
            val first = viewModel(saved)
            first.onPeriodChange(StatisticsPeriodKind.YEAR)
            first.onChildOpen(first.breakdown().children[7])
            first.onCategoryOpen(FixtureAnalysis.strength.id)
            first.onMetricChange(BreakdownMetric.VOLUME)
            first.onViewChange(AnalysisView.YEARLY)
            first.onYearToggle(2024)
            first.onYearlyMetricChange(BreakdownMetric.SETS)
            first.onYearlyCategoryChange(FixtureAnalysis.strength.id)
            first.onYearlyExerciseChange(FixtureDataset.benchPress.id)
            first.onViewChange(AnalysisView.DURATION)
            first.onRangeChange(GraphRange.SIX_MONTHS)
            first.onPointSelect(0)

            val second = viewModel(saved)
            val state = second.uiState.value
            assertEquals(AnalysisView.DURATION, state.view)
            assertEquals(GraphRange.SIX_MONTHS, state.duration.range)
            assertEquals(0, state.duration.selectedIndex)
            second.onViewChange(AnalysisView.YEARLY)
            assertEquals(listOf(2024, 2025, 2026), second.uiState.value.yearly.years)
            assertEquals(BreakdownMetric.SETS, second.uiState.value.yearly.metric)
            assertEquals(FixtureDataset.benchPress.id, second.uiState.value.yearly.exerciseId)
            second.onViewChange(AnalysisView.BREAKDOWN)
            val breakdown = second.breakdown()
            assertEquals(StatisticsPeriodKind.MONTH, breakdown.period)
            assertEquals(BreakdownMetric.VOLUME, breakdown.metric)
            assertEquals("Strength", breakdown.openCategory?.name)
            second.onUp()
            second.onUp()
            assertEquals(StatisticsPeriodKind.YEAR, second.breakdown().period)
            assertFalse(second.uiState.value.canGoUp)
        }
}
