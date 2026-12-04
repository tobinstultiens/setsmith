package io.github.tobinstultiens.setsmith.feature.progress.exercise

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.navigation.ProgressKey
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Which tabs the progress screen has for which exercise types, which one opens first, and that the choice is kept. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val cardio = Category(id = 2, name = "Cardio", color = 0xFF43A047.toInt())
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises, FixtureDataset.sets)
    private val categories = FakeCategoryRepository(listOf(chest, cardio))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exercise: Exercise,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): ProgressViewModel {
        val viewModel = ProgressViewModel(ProgressKey(exercise.id), savedState, exercises, categories)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `a weight and reps exercise has all three tabs and opens on Records, with its name and category`() =
        runTest {
            val state = viewModel(FixtureDataset.benchPress).uiState.value

            assertEquals(listOf(ProgressTab.RECORDS, ProgressTab.STATISTICS, ProgressTab.GOALS), state.tabs)
            assertEquals(ProgressTab.RECORDS, state.selected)
            assertEquals("Bench press", state.exerciseName)
            assertEquals("Chest", state.categoryName)
            assertEquals(chest.color, state.categoryColor)
        }

    @Test
    fun `every other type has no Records tab and opens on Statistics`() =
        runTest {
            val others = FixtureDataset.exercises.filter { it.type != ExerciseType.WEIGHT_AND_REPS }
            assertTrue(others.size >= 9)
            for (exercise in others) {
                val state = viewModel(exercise).uiState.value
                assertEquals(exercise.name, listOf(ProgressTab.STATISTICS, ProgressTab.GOALS), state.tabs)
                assertEquals(exercise.name, ProgressTab.STATISTICS, state.selected)
            }
            assertEquals("Cardio", viewModel(FixtureDataset.run).uiState.value.categoryName)
        }

    @Test
    fun `the chosen tab is kept in the saved state, and one that does not apply is ignored`() =
        runTest {
            val saved = SavedStateHandle()
            val viewModel = viewModel(FixtureDataset.benchPress, saved)

            viewModel.onTabSelected(ProgressTab.GOALS)
            assertEquals(ProgressTab.GOALS, viewModel.uiState.value.selected)

            // A new ViewModel on the same saved state, as after rotation or the app being killed.
            assertEquals(ProgressTab.GOALS, viewModel(FixtureDataset.benchPress, saved).uiState.value.selected)

            val run = viewModel(FixtureDataset.run, SavedStateHandle(mapOf("progressTab" to "RECORDS")))
            assertEquals(ProgressTab.STATISTICS, run.uiState.value.selected)
        }

    @Test
    fun `nothing is offered while the exercise is unknown`() =
        runTest {
            val state =
                viewModel(
                    Exercise(id = 999, name = "Gone", categoryId = 1, type = ExerciseType.REPS),
                ).uiState.value

            assertTrue(state.isLoading)
            assertEquals(emptyList<ProgressTab>(), state.tabs)
        }
}
