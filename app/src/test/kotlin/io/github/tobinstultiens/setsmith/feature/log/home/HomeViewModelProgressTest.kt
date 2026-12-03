package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.navigation.HomeKey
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** The completed and total sets per exercise on the home screen (LOG-09). */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelProgressTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): HomeViewModel {
        val viewModel =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(MutableClock("2026-12-02T12:00:00Z")),
                settings,
                workouts,
                FakeExerciseRepository(listOf(bench, squat)),
                FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt()))),
                replaceExerciseIn(workouts),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts),
                HomeKey(),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        exercise: Exercise,
        count: Int,
        done: Int,
    ) {
        repeat(count) { index ->
            val set = workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = today, weightKg = 50.0, reps = 5))
            if (index < done) workouts.updateSetCompleted(set.id, true)
        }
    }

    @Test
    fun `with the setting off no progress is shown`() =
        runTest {
            log(bench, 3, done = 2)

            assertFalse(viewModel().uiState.value.showProgress)
        }

    @Test
    fun `with the setting on each exercise has its completed and total sets`() =
        runTest {
            settings.setMarkSetsComplete(true)
            log(bench, 3, done = 2)
            log(squat, 2, done = 0)

            val state = viewModel().uiState.value

            assertTrue(state.showProgress)
            assertEquals(
                listOf(CompletionProgress(2, 3), CompletionProgress(0, 2)),
                state.exercises.map { it.progress },
            )
        }

    @Test
    fun `the counts cover all sets even when the display options show only some`() =
        runTest {
            settings.setMarkSetsComplete(true)
            settings.setHomeDisplayOptions(HomeDisplayOptions.Default.copy(maxSets = 1))
            log(bench, 4, done = 3)

            val exercise =
                viewModel()
                    .uiState.value.exercises
                    .single()

            assertEquals(1, exercise.sets.size)
            assertEquals(CompletionProgress(3, 4), exercise.progress)
        }

    @Test
    fun `the counts follow a tick and turning the setting off and on loses nothing`() =
        runTest {
            settings.setMarkSetsComplete(true)
            log(bench, 2, done = 0)
            val viewModel = viewModel()

            workouts.updateSetCompleted(1, true)
            assertEquals(
                CompletionProgress(1, 2),
                viewModel.uiState.value.exercises
                    .single()
                    .progress,
            )

            settings.setMarkSetsComplete(false)
            assertFalse(viewModel.uiState.value.showProgress)
            settings.setMarkSetsComplete(true)
            assertTrue(viewModel.uiState.value.showProgress)
            assertEquals(
                CompletionProgress(1, 2),
                viewModel.uiState.value.exercises
                    .single()
                    .progress,
            )
        }
}
