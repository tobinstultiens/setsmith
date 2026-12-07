package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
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
import java.time.LocalDate

/** The effort row of the Track tab (EFF-02): choosing, saving, selecting, updating, rotation and "Track effort". */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelEffortTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val plank = Exercise(id = 2, name = "Plank", categoryId = 2, type = ExerciseType.TIME)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, plank))

    private val eight = checkNotNull(Effort.of(8))
    private val nine = checkNotNull(Effort.of(9))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exercise: Exercise = bench,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(exercise.id, today.toString()),
                savedState = savedState,
                settings = settings,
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
                addDrop = AddDropUseCase(workouts, settings, FakeSetAutomation()),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, FakeSetAutomation()),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        weightKg: Double,
        reps: Int,
        effort: Effort? = null,
    ) = workouts.addSet(
        WorkoutSet(exerciseId = bench.id, date = today, weightKg = weightKg, reps = reps, effort = effort),
    )

    private suspend fun storedEfforts() = workouts.observeSetsOn(today, bench.id).first().map { it.effort }

    @Test
    fun `the row starts empty, a tap chooses an effort and a tap on the chosen one clears it`() =
        runTest {
            val viewModel = viewModel()
            assertTrue(viewModel.uiState.value.showEffort)
            assertNull(viewModel.uiState.value.effort)

            viewModel.onEffortSelect(eight)
            assertEquals(eight, viewModel.uiState.value.effort)

            viewModel.onEffortSelect(nine)
            assertEquals(nine, viewModel.uiState.value.effort)

            // The row calls back with null when the chosen one is tapped again.
            viewModel.onEffortSelect(null)
            assertNull(viewModel.uiState.value.effort)
        }

    @Test
    fun `save stores the chosen effort with the set and clears the row, the values stay`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightChange(60.0)
            viewModel.onRepsChange(8.0)
            viewModel.onEffortSelect(eight)

            viewModel.onSaveClick()

            assertEquals(listOf(eight), storedEfforts())
            val state = viewModel.uiState.value
            assertNull(state.effort)
            assertEquals(60.0, state.weight, 0.0)
            assertEquals(8, state.reps)
            assertEquals(
                eight,
                state.sets
                    .single()
                    .set.effort,
            )
        }

    @Test
    fun `saving without an effort stores none`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightChange(60.0)
            viewModel.onRepsChange(8.0)

            viewModel.onSaveClick()

            assertEquals(listOf<Effort?>(null), storedEfforts())
        }

    @Test
    fun `a save that is refused keeps the chosen effort`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEffortSelect(eight)

            viewModel.onSaveClick()

            assertTrue(storedEfforts().isEmpty())
            assertEquals(eight, viewModel.uiState.value.effort)
        }

    @Test
    fun `selecting a saved set shows its effort, deselecting clears the row`() =
        runTest {
            val withEffort = log(60.0, 8, eight)
            val without = log(60.0, 7)
            val viewModel = viewModel()

            viewModel.onSetClick(withEffort.id)
            assertEquals(eight, viewModel.uiState.value.effort)

            viewModel.onSetClick(without.id)
            assertNull(viewModel.uiState.value.effort)

            viewModel.onSetClick(withEffort.id)
            viewModel.onSetClick(withEffort.id)
            assertNull(viewModel.uiState.value.selectedSetId)
            assertNull(viewModel.uiState.value.effort)
        }

    @Test
    fun `update stores a changed effort and clears the row`() =
        runTest {
            val set = log(60.0, 8, eight)
            val viewModel = viewModel()
            viewModel.onSetClick(set.id)

            viewModel.onEffortSelect(nine)
            viewModel.onUpdateClick()

            assertEquals(listOf(nine), storedEfforts())
            assertNull(viewModel.uiState.value.selectedSetId)
            assertNull(viewModel.uiState.value.effort)
        }

    @Test
    fun `update with the row cleared removes the set's effort`() =
        runTest {
            val set = log(60.0, 8, eight)
            val viewModel = viewModel()
            viewModel.onSetClick(set.id)

            viewModel.onEffortSelect(null)
            viewModel.onUpdateClick()

            assertEquals(listOf<Effort?>(null), storedEfforts())
        }

    @Test
    fun `clear and delete empty the row`() =
        runTest {
            val set = log(60.0, 8, eight)
            val viewModel = viewModel()
            viewModel.onEffortSelect(nine)
            viewModel.onClearClick()
            assertNull(viewModel.uiState.value.effort)

            viewModel.onSetClick(set.id)
            assertEquals(eight, viewModel.uiState.value.effort)
            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()
            assertNull(viewModel.uiState.value.effort)
        }

    @Test
    fun `the chosen effort survives the screen being recreated`() =
        runTest {
            val savedState = SavedStateHandle()
            viewModel(savedState = savedState).onEffortSelect(nine)

            val after = viewModel(savedState = savedState).uiState.value

            assertEquals(nine, after.effort)
        }

    @Test
    fun `a type without reps has the row too and saves its effort`() =
        runTest {
            val viewModel = viewModel(exercise = plank)
            assertTrue(viewModel.uiState.value.showEffort)
            viewModel.onDurationChange(60)
            viewModel.onEffortSelect(Effort.of(10))

            viewModel.onSaveClick()

            assertEquals(
                Effort.of(10),
                workouts
                    .observeSetsOn(today, plank.id)
                    .first()
                    .single()
                    .effort,
            )
        }

    @Test
    fun `with Track effort off the row is hidden, save stores none and update keeps the stored effort`() =
        runTest {
            val set = log(60.0, 8, eight)
            val viewModel = viewModel()
            // A choice made while the setting was on is not saved once it is off.
            viewModel.onEffortSelect(nine)
            settings.setTrackEffort(false)
            assertFalse(viewModel.uiState.value.showEffort)

            viewModel.onSaveClick()
            assertEquals(listOf(eight, null), storedEfforts())

            viewModel.onSetClick(set.id)
            viewModel.onRepsChange(9.0)
            viewModel.onUpdateClick()
            assertEquals(listOf(eight, null), storedEfforts())
            assertEquals(9, workouts.getSet(set.id)?.reps)

            settings.setTrackEffort(true)
            assertTrue(viewModel.uiState.value.showEffort)
        }
}
