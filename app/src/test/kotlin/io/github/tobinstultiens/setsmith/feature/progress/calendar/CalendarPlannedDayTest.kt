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
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** A day of planned sets only (EFF-06) is no workout in the calendar: no mark, not counted, no dot of its own. */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarPlannedDayTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val firstOfMonth = LocalDate.of(2026, 12, 1)
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts = FakeWorkoutRepository()
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun add(
        exercise: Exercise,
        date: LocalDate,
        planned: Boolean,
    ) = workouts.addSet(
        WorkoutSet(exerciseId = exercise.id, date = date, weightKg = 80.0, reps = 5, isPlanned = planned),
    )

    @Test
    fun `a day of planned sets only has no mark and is not counted, a planned set adds no dot`() =
        runTest {
            add(bench, firstOfMonth, planned = false)
            add(squat, firstOfMonth, planned = true)
            add(squat, today, planned = true)
            val viewModel =
                CalendarViewModel(
                    CalendarKey(),
                    SavedStateHandle(),
                    CurrentDate(MutableClock("2026-12-02T12:00:00Z")),
                    settings,
                    workouts,
                    workouts,
                    FakeExerciseRepository(listOf(bench, squat)),
                    ObserveCategoriesInOrderUseCase(FakeCategoryRepository(listOf(chest, legs)), settings),
                    FakeSupersetRepository(workouts),
                    FakeWorkoutTimeRepository(workouts),
                )
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))

            val state = viewModel.uiState.value

            assertEquals(1, state.workoutCount)
            assertNull(state.dots[today])
            assertEquals(listOf(chest.color), state.dots.getValue(firstOfMonth).colors)
        }
}
