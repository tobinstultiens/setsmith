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
import java.time.ZoneOffset

/** What the day panel of the calendar (UI-11) shows besides the sets: categories, duration and the top set. */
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

    private fun TestScope.viewModel(): CalendarViewModel {
        val viewModel =
            CalendarViewModel(
                CalendarKey(),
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
}
