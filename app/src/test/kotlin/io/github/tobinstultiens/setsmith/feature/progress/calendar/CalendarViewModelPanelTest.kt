package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/** The day panel of the calendar (UI-11): categories, duration, the top set, and which day is selected on opening. */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelPanelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)

    private val clock = MutableClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val times = FakeWorkoutTimeRepository(workouts)
    private val exercises = FakeExerciseRepository(listOf(bench, squat))
    private val categories = FakeCategoryRepository(listOf(chest, legs))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(key: CalendarKey = CalendarKey()): CalendarViewModel {
        val viewModel =
            CalendarViewModel(
                key,
                SavedStateHandle(),
                CurrentDate(clock),
                settings,
                workouts,
                workouts,
                exercises,
                ObserveCategoriesInOrderUseCase(categories, settings),
                FakeSupersetRepository(workouts),
                times,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        exercise: Exercise,
        date: LocalDate,
        weightKg: Double = 50.0,
        reps: Int = 8,
    ) = workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = date, weightKg = weightKg, reps = reps))

    @Test
    fun `the panel numbers a set's drops with it and counts the set once (EFF-03)`() =
        runTest {
            val first = log(bench, today, 80.0)
            log(bench, today, 82.5)
            workouts.addDrop(first.id, WorkoutSet(exerciseId = bench.id, date = today, weightKg = 60.0, reps = 10))
            val viewModel = viewModel()
            viewModel.onDayClick(today)

            val exercise =
                viewModel.uiState.value.panel!!
                    .exercises
                    .single()
            assertEquals(listOf(1, 1, 2), exercise.sets.map { it.number })
            assertEquals(listOf(false, true, false), exercise.sets.map { it.isDrop })
            assertEquals(2, exercise.setCount)
        }

    @Test
    fun `the panel names the day's categories, its finished duration and the top set of each exercise`() =
        runTest {
            log(bench, today, weightKg = 60.0, reps = 8)
            log(bench, today, weightKg = 67.5, reps = 5)
            log(squat, today, weightKg = 100.0, reps = 3)
            val start = Instant.parse("2026-12-02T10:00:00Z")
            times.put(
                WorkoutTime(
                    today,
                    TimePoint(start, ZoneOffset.UTC),
                    TimePoint(start.plusSeconds(52 * 60L), ZoneOffset.UTC),
                ),
            )
            val viewModel = viewModel()

            viewModel.onDayClick(today)

            val panel = viewModel.uiState.value.panel!!
            assertEquals(listOf("Chest", "Legs"), panel.categoryNames)
            assertEquals(Duration.ofMinutes(52), panel.duration)
            val benchLine = panel.exercises.first { it.exerciseId == bench.id }
            assertEquals(2, benchLine.sets.size)
            assertEquals(67.5, benchLine.topSet!!.weightKg, 0.0)
            assertEquals(5, benchLine.topSet!!.reps)
            assertEquals(
                100.0,
                panel.exercises
                    .first { it.exerciseId == squat.id }
                    .topSet!!
                    .weightKg,
                0.0,
            )
        }

    @Test
    fun `a workout timer that still runs gives the panel no duration`() =
        runTest {
            log(bench, today)
            times.put(WorkoutTime(today, TimePoint(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC)))
            val viewModel = viewModel()

            viewModel.onDayClick(today)

            assertNull(
                viewModel.uiState.value.panel!!
                    .duration,
            )
        }

    @Test
    fun `the calendar opens with today selected and its panel, with a workout today`() =
        runTest {
            log(bench, today)

            val state = viewModel().uiState.value

            assertEquals(today, state.selectedDate)
            assertEquals(listOf("Bench Press"), state.panel!!.exercises.map { it.name })
        }

    @Test
    fun `the calendar opens with today selected and a panel for the empty day, without a workout today`() =
        runTest {
            log(bench, LocalDate.of(2026, 12, 1))

            val state = viewModel().uiState.value

            assertEquals(today, state.selectedDate)
            assertEquals(today, state.panel!!.date)
            assertEquals(emptyList<CalendarExerciseUi>(), state.panel!!.exercises)
        }

    @Test
    fun `the calendar opens with the day of its key selected, and the month change keeps the selection`() =
        runTest {
            val day = LocalDate.of(2026, 11, 20)
            log(bench, day)
            val viewModel = viewModel(CalendarKey(date = day.toString()))

            assertEquals(day, viewModel.uiState.value.selectedDate)
            assertEquals(YearMonth.of(2026, 11), viewModel.uiState.value.month)

            viewModel.onNextMonth()
            assertEquals(YearMonth.of(2026, 12), viewModel.uiState.value.month)
            assertEquals(day, viewModel.uiState.value.selectedDate)

            viewModel.onDayClick(LocalDate.of(2026, 12, 9))
            viewModel.onPreviousMonth()
            assertEquals(LocalDate.of(2026, 12, 9), viewModel.uiState.value.selectedDate)

            viewModel.onTodayClick()
            assertEquals(today, viewModel.uiState.value.selectedDate)
            assertEquals(YearMonth.of(2026, 12), viewModel.uiState.value.month)
        }

    @Test
    fun `the date picker opens with no selection and no panel`() =
        runTest {
            val state = viewModel(CalendarKey(pickRequest = "copy-workout")).uiState.value

            assertNull(state.selectedDate)
            assertNull(state.panel)
        }
}
