package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The previous-workout and next-workout controls of the calendar: where they point, and what they select. */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarWorkoutStepViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt())
    private val cardio = Category(id = 3, name = "Cardio", color = 0xFF43A047.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 3, name = "Run", categoryId = 3, type = ExerciseType.DISTANCE_AND_TIME)

    // Today is 2 December 2026.
    private val clock = MutableClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, squat, run))
    private val categories = FakeCategoryRepository(listOf(chest, legs, cardio))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        key: CalendarKey = CalendarKey(),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): CalendarViewModel {
        val viewModel =
            CalendarViewModel(
                key,
                savedState,
                CurrentDate(clock),
                settings,
                workouts,
                workouts,
                exercises,
                ObserveCategoriesInOrderUseCase(categories, settings),
                FakeSupersetRepository(workouts),
                FakeWorkoutTimeRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun date(
        year: Int,
        month: Int,
        day: Int,
    ) = LocalDate.of(year, month, day)

    private suspend fun log(
        exercise: Exercise,
        date: LocalDate,
    ) = workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = date, weightKg = 50.0, reps = 8))

    // Bench: 28 Oct, 3 Nov, 30 Nov, 10 Dec. Squat: 1 Dec. Run: 15 Nov and 20 Dec.
    private suspend fun logHistory() {
        listOf(date(2026, 10, 28), date(2026, 11, 3), date(2026, 11, 30), date(2026, 12, 10)).forEach {
            log(bench, it)
        }
        log(squat, date(2026, 12, 1))
        log(run, date(2026, 11, 15))
        log(run, date(2026, 12, 20))
    }

    @Test
    fun `without a selected day it starts from today when its month is shown`() =
        runTest {
            logHistory()

            val state = viewModel().uiState.value

            assertNull(state.selectedDate)
            assertEquals(date(2026, 12, 1), state.previousWorkout)
            assertEquals(date(2026, 12, 10), state.nextWorkout)
        }

    @Test
    fun `without a selected day it starts at the edge of another month, so the first step lands in it`() =
        runTest {
            logHistory()
            val viewModel = viewModel()

            viewModel.onMonthChange(YearMonth.of(2026, 11))

            // Back from the end of November: the last workout of November. Forward from the end of October: the first.
            assertEquals(date(2026, 11, 30), viewModel.uiState.value.previousWorkout)
            assertEquals(date(2026, 11, 3), viewModel.uiState.value.nextWorkout)
        }

    @Test
    fun `from the selected day the targets are the nearest workouts, whichever month they are in`() =
        runTest {
            logHistory()
            val viewModel = viewModel()

            viewModel.onDayClick(date(2026, 11, 30))

            assertEquals(date(2026, 11, 15), viewModel.uiState.value.previousWorkout)
            assertEquals(date(2026, 12, 1), viewModel.uiState.value.nextWorkout)
        }

    @Test
    fun `stepping selects the day, shows its panel and changes the month across a month boundary`() =
        runTest {
            logHistory()
            val viewModel = viewModel()
            viewModel.onDayClick(date(2026, 12, 1))
            assertEquals(YearMonth.of(2026, 12), viewModel.uiState.value.month)

            viewModel.onPreviousWorkoutClick()

            val state = viewModel.uiState.value
            assertEquals(date(2026, 11, 30), state.selectedDate)
            assertEquals(YearMonth.of(2026, 11), state.month)
            assertEquals(date(2026, 11, 30), state.panel!!.date)
            assertEquals(listOf("Bench Press"), state.panel!!.exercises.map { it.name })

            viewModel.onNextWorkoutClick()
            viewModel.onNextWorkoutClick()
            assertEquals(date(2026, 12, 10), viewModel.uiState.value.selectedDate)
            assertEquals(YearMonth.of(2026, 12), viewModel.uiState.value.month)
        }

    @Test
    fun `an active filter makes the controls skip the days it hides`() =
        runTest {
            logHistory()
            val viewModel = viewModel()
            viewModel.onDayClick(date(2026, 12, 1))

            // Only the Cardio category: the run on 15 November and 20 December.
            viewModel.onFilterCategoryToggle(cardio.id)
            assertEquals(date(2026, 11, 15), viewModel.uiState.value.previousWorkout)
            assertEquals(date(2026, 12, 20), viewModel.uiState.value.nextWorkout)

            viewModel.onPreviousWorkoutClick()
            assertEquals(date(2026, 11, 15), viewModel.uiState.value.selectedDate)
            assertEquals(YearMonth.of(2026, 11), viewModel.uiState.value.month)
            // From there nothing earlier passes the filter.
            assertNull(viewModel.uiState.value.previousWorkout)
            assertEquals(date(2026, 12, 20), viewModel.uiState.value.nextWorkout)
        }

    @Test
    fun `an exercise filter with a criterion is respected, and clearing the filter brings the days back`() =
        runTest {
            logHistory()
            val viewModel = viewModel()
            viewModel.onDayClick(date(2026, 11, 30))

            viewModel.onFilterExerciseChange(bench.id)
            assertEquals(date(2026, 11, 3), viewModel.uiState.value.previousWorkout)
            assertEquals(date(2026, 12, 10), viewModel.uiState.value.nextWorkout)

            viewModel.onFilterWeightChange("80")
            // No bench set reaches 80 kg: nothing passes.
            assertNull(viewModel.uiState.value.previousWorkout)
            assertNull(viewModel.uiState.value.nextWorkout)

            viewModel.onFilterClear()
            assertEquals(date(2026, 11, 15), viewModel.uiState.value.previousWorkout)
        }

    @Test
    fun `at both ends there is no target and the click does nothing`() =
        runTest {
            logHistory()
            val viewModel = viewModel()

            viewModel.onDayClick(date(2026, 10, 28))
            assertNull(viewModel.uiState.value.previousWorkout)
            viewModel.onPreviousWorkoutClick()
            assertEquals(date(2026, 10, 28), viewModel.uiState.value.selectedDate)

            viewModel.onDayClick(date(2026, 12, 20))
            assertNull(viewModel.uiState.value.nextWorkout)
            viewModel.onNextWorkoutClick()
            assertEquals(date(2026, 12, 20), viewModel.uiState.value.selectedDate)
        }

    @Test
    fun `with no workouts at all both controls are off`() =
        runTest {
            val state = viewModel().uiState.value

            assertNull(state.previousWorkout)
            assertNull(state.nextWorkout)
        }

    @Test
    fun `in the list view it starts from today and loads back to the year of the workout it steps to`() =
        runTest {
            log(bench, date(2026, 1, 10))
            log(bench, date(2023, 6, 10))
            val viewModel = viewModel()
            viewModel.onViewChange(CalendarView.LIST)
            assertEquals(date(2026, 1, 10), viewModel.uiState.value.previousWorkout)

            viewModel.onPreviousWorkoutClick()
            assertEquals(date(2023, 6, 10), viewModel.uiState.value.previousWorkout)
            viewModel.onPreviousWorkoutClick()

            val state = viewModel.uiState.value
            assertEquals(date(2023, 6, 10), state.selectedDate)
            // Four years are loaded now, so the entry is in the list to be scrolled to.
            assertTrue(state.entries.any { it.date == date(2023, 6, 10) })
            assertNull(state.previousWorkout)
            assertEquals(date(2026, 1, 10), state.nextWorkout)
        }

    @Test
    fun `the picker has no controls`() =
        runTest {
            logHistory()

            val state = viewModel(CalendarKey(pickRequest = "date")).uiState.value

            assertNull(state.previousWorkout)
            assertNull(state.nextWorkout)
        }

    @Test
    fun `the day stepped to is restored with the saved state`() =
        runTest {
            logHistory()
            val saved = SavedStateHandle()
            val first = viewModel(savedState = saved)
            first.onDayClick(date(2026, 12, 1))
            first.onPreviousWorkoutClick()

            val restored = viewModel(savedState = saved).uiState.value

            assertEquals(date(2026, 11, 30), restored.selectedDate)
            assertEquals(YearMonth.of(2026, 11), restored.month)
            assertEquals(date(2026, 11, 15), restored.previousWorkout)
        }
}
