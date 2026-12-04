package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.navigation.ExerciseOverviewKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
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

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseOverviewViewModelTest {
    private val bench =
        Exercise(
            id = 1,
            name = "Bench Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            notes = "Elbows tucked",
            link = "https://example.com",
        )
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench), sharedWorkouts = workouts)
    private val history = FakeExerciseHistoryRepository(workouts)
    private val key = ExerciseOverviewKey(bench.id)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun overview(savedState: SavedStateHandle = SavedStateHandle()) =
        ExerciseOverviewViewModel(key, savedState, exercises, history).also { viewModel ->
            // The state is only built while it is observed.
            viewModel.uiState.onEach {}.launchIn(kotlinx.coroutines.CoroutineScope(Dispatchers.Main))
        }

    private suspend fun log(date: String) {
        workouts.addSet(WorkoutSet(exerciseId = bench.id, date = LocalDate.parse(date), weightKg = 80.0, reps = 8))
    }

    @Test
    fun `it shows the exercise, its notes and the most recent day it was logged`() =
        runTest {
            log("2026-11-02")
            log("2026-12-01")

            val state = overview().uiState.value

            assertEquals(false, state.isLoading)
            assertEquals("Bench Press", state.exerciseName)
            assertEquals(OverviewTab.History, state.tab)
            assertEquals(LocalDate.of(2026, 12, 1), state.latestDay)
            assertEquals("Elbows tucked", state.exerciseNotes)
            assertTrue(state.canOpenExerciseLink)
            assertTrue(state.hasRecords)
        }

    @Test
    fun `an exercise that was never logged has no latest day`() {
        assertNull(overview().uiState.value.latestDay)
    }

    @Test
    fun `the chosen tab survives the ViewModel being recreated from the saved state`() {
        val saved = SavedStateHandle()
        overview(saved).onTabChange(OverviewTab.Graph)

        assertEquals(OverviewTab.Graph, overview(saved).uiState.value.tab)
    }

    @Test
    fun `opening it and changing the tab store nothing`() =
        runTest {
            log("2026-12-01")
            val sets = workouts.allSets
            val updates = exercises.writtenUpdates.toList()

            val viewModel = overview()
            viewModel.onTabChange(OverviewTab.Graph)
            viewModel.onNotesOpen()
            viewModel.onNotesClose()

            assertEquals(sets, workouts.allSets)
            assertEquals(updates, exercises.writtenUpdates)
            assertTrue(workouts.allComments.isEmpty())
        }

    @Test
    fun `the history of the overview is read-only and its select, copy and edit do nothing`() =
        runTest {
            log("2026-12-01")
            val before = workouts.allSets
            val viewModel =
                HistoryViewModel(
                    key,
                    SavedStateHandle(),
                    FakeSettingsRepository(),
                    history,
                    exercises,
                    CopySetsUseCase(SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())),
                )
            viewModel.uiState.onEach {}.launchIn(kotlinx.coroutines.CoroutineScope(Dispatchers.Main))
            viewModel.onShown()
            val setId = before.first().id

            viewModel.onSelectToggle()
            viewModel.onSetClick(setId)
            viewModel.onCopyClick()
            viewModel.onEditClick(setId)

            val state = viewModel.uiState.value
            assertTrue(state.isReadOnly)
            assertNull(state.copyDate)
            assertEquals(false, state.isSelecting)
            assertNull(state.exit)
            assertEquals(before, workouts.allSets)
        }

    @Test
    fun `the history of the training screen is not read-only`() {
        val viewModel =
            HistoryViewModel(
                TrainingKey(bench.id, "2026-12-02"),
                SavedStateHandle(),
                FakeSettingsRepository(),
                history,
                exercises,
                CopySetsUseCase(SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())),
            )
        viewModel.uiState.onEach {}.launchIn(kotlinx.coroutines.CoroutineScope(Dispatchers.Main))

        assertEquals(false, viewModel.uiState.value.isReadOnly)
        assertEquals(LocalDate.of(2026, 12, 2), viewModel.uiState.value.copyDate)
    }
}
