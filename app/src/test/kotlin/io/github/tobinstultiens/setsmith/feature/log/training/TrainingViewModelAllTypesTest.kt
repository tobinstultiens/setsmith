package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

/** The training screen's main flow, driven through the ViewModel for each of the ten exercise types. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(Parameterized::class)
class TrainingViewModelAllTypesTest(
    private val type: ExerciseType,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types(): List<ExerciseType> = ExerciseType.entries
    }

    private val today = LocalDate.of(2026, 12, 2)
    private val exercise = Exercise(id = 1, name = "Any", categoryId = 1, type = type)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(exercise))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(exercise.id, today.toString()),
                savedState = savedState,
                settings = FakeSettingsRepository(),
                workouts = workouts,
                exercises = exercises,
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                supersets = FakeSupersetRepository(workouts),
                completeSet = completeSetUseCase(workouts, FakeSetAutomation()),
                restTimerTools = restTimerTools(),
                addDrop = AddDropUseCase(workouts, FakeSettingsRepository(), FakeSetAutomation()),
                markDone = MarkPlannedSetDoneUseCase(workouts, FakeSettingsRepository(), FakeSetAutomation()),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun TrainingViewModel.enter(
        weight: Double,
        reps: Double,
        distance: Double,
        seconds: Long,
    ) {
        if (type.hasWeight) onWeightChange(weight)
        if (type.hasReps) onRepsChange(reps)
        if (type.hasDistance) onDistanceChange(distance)
        if (type.hasTime) onDurationChange(seconds)
    }

    private suspend fun storedSets() = workouts.observeSetsOn(today, exercise.id).first()

    @Test
    fun `an empty entry cannot be saved and the state says why`() =
        runTest {
            val viewModel = viewModel()

            assertFalse(viewModel.uiState.value.canSave)
            assertEquals(SetError.EMPTY, viewModel.uiState.value.saveError)
            viewModel.onSaveClick()
            assertTrue(storedSets().isEmpty())
        }

    @Test
    fun `enter, save, select, update and delete work for the type`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = 80.0, reps = 8.0, distance = 5.0, seconds = 1500)
            assertTrue(viewModel.uiState.value.canSave)
            assertNull(viewModel.uiState.value.saveError)

            viewModel.onSaveClick()
            viewModel.onSaveClick()

            val set = storedSets().first()
            assertEquals(2, storedSets().size)
            assertEquals(if (type.hasWeight) 80.0 else 0.0, set.weightKg, 0.0)
            assertEquals(if (type.hasReps) 8 else 0, set.reps)
            assertEquals(if (type.hasDistance) 5.0 else 0.0, set.distanceMetres / 1000.0, 0.0)
            assertEquals(if (type.hasTime) 1500L else 0L, set.durationSeconds)

            viewModel.onSetClick(set.id)
            val selected = viewModel.uiState.value
            assertEquals(set.id, selected.selectedSetId)
            assertEquals(type, selected.exerciseType)
            assertEquals(if (type.hasWeight) 80.0 else 0.0, selected.weight, 0.0)
            assertEquals(if (type.hasReps) 8 else 0, selected.reps)
            assertEquals(if (type.hasDistance) 5.0 else 0.0, selected.distance, 0.0)
            assertEquals(if (type.hasTime) 1500L else 0L, selected.durationSeconds)

            viewModel.enter(weight = 85.0, reps = 5.0, distance = 7.5, seconds = 2000)
            viewModel.onUpdateClick()
            val updated = storedSets().first()
            assertEquals(set.id, updated.id)
            assertEquals(if (type.hasWeight) 85.0 else 0.0, updated.weightKg, 0.0)
            assertEquals(if (type.hasReps) 5 else 0, updated.reps)
            assertEquals(if (type.hasDistance) 7500.0 else 0.0, updated.distanceMetres, 0.0)
            assertEquals(if (type.hasTime) 2000L else 0L, updated.durationSeconds)
            assertNull(viewModel.uiState.value.selectedSetId)

            viewModel.onSetClick(set.id)
            viewModel.onDeleteClick()
            assertTrue(viewModel.uiState.value.isConfirmingDelete)
            viewModel.onDeleteConfirm()
            assertEquals(1, storedSets().size)
            assertEquals(
                listOf(1),
                viewModel.uiState.value.sets
                    .map { it.number },
            )
        }

    @Test
    fun `pre-fill and clear follow the type`() =
        runTest {
            val first = viewModel()
            first.enter(weight = 80.0, reps = 8.0, distance = 5.0, seconds = 1500)
            first.onSaveClick()

            val reopened = viewModel().uiState.value
            assertEquals(if (type.hasWeight) 80.0 else 0.0, reopened.weight, 0.0)
            assertEquals(if (type.hasReps) 8 else 0, reopened.reps)
            assertEquals(if (type.hasDistance) 5.0 else 0.0, reopened.distance, 0.0)
            assertEquals(if (type.hasTime) 1500L else 0L, reopened.durationSeconds)

            first.onClearClick()
            val cleared = first.uiState.value
            assertFalse(cleared.canSave)
            assertEquals(0.0, cleared.distance, 0.0)
            assertEquals(0L, cleared.durationSeconds)
            assertEquals(DistanceUnit.KILOMETRES, cleared.distanceUnit)
        }
}
