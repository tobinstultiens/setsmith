package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * Drop sets on the training screen (EFF-03): when Drop is there and enabled, which set it drops from, the pop-up's
 * steps and weights (kg and lb), choosing a step, a changed weight, Save drop, "Not a drop", Clear, rotation, the
 * superset jump, and selecting, updating and deleting drops and sets with drops.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelDropTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val plank = Exercise(id = 2, name = "Plank", categoryId = 2, type = ExerciseType.TIME)
    private val row = Exercise(id = 3, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, plank, row))
    private val supersets = FakeSupersetRepository(workouts)
    private val automation = FakeSetAutomation()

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
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), automation),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                supersets = supersets,
                completeSet = completeSetUseCase(workouts, automation),
                restTimerTools = restTimerTools(),
                addDrop = AddDropUseCase(workouts, settings, automation),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, automation),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, automation),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        weightKg: Double,
        reps: Int = 8,
        exercise: Exercise = bench,
    ) = workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = today, weightKg = weightKg, reps = reps))

    private suspend fun stored() = workouts.observeSetsOn(today, bench.id).first()

    private val TrainingViewModel.drop get() = uiState.value.drop

    @Test
    fun `a drop whose set is missing leaves Drop disabled, selected or the day's last`() =
        runTest {
            // Possible after restoring a backup: the drop counts as a set, but no drop can follow it.
            val orphan =
                workouts.addSet(
                    WorkoutSet(
                        exerciseId = bench.id,
                        date = today,
                        weightKg = 40.0,
                        reps = 8,
                        parentSetId = 9_999,
                        setType = SetType.DROP,
                    ),
                )
            val viewModel = viewModel()
            assertFalse("the day's last set is the drop", viewModel.drop.canDrop)

            viewModel.onSetClick(orphan.id)
            assertFalse("the drop selected", viewModel.drop.canDrop)
            viewModel.onDropClick()
            assertNull("no pop-up", viewModel.drop.sheet)
        }

    /** Opens the pop-up and chooses [percent]. */
    private fun TrainingViewModel.dropTo(percent: Int) {
        onDropClick()
        onDropStepSelect(percent)
    }

    @Test
    fun `Drop is there for a weight exercise only, and disabled until the day has a set`() =
        runTest {
            val atBench = viewModel()
            assertTrue(atBench.drop.isAvailable)
            assertFalse(atBench.drop.canDrop)
            atBench.onDropClick()
            assertNull("nothing to drop from", atBench.drop.sheet)

            log(60.0)
            assertTrue(atBench.drop.canDrop)

            val atPlank = viewModel(plank)
            assertFalse(atPlank.drop.isAvailable)
        }

    @Test
    fun `without a selection Drop drops from the day's last set, never from a drop`() =
        runTest {
            log(60.0)
            val second = log(62.5)
            val viewModel = viewModel()
            viewModel.dropTo(50)
            viewModel.onRepsChange(10.0)
            viewModel.onSaveClick()

            viewModel.onDropClick()
            val sheet = viewModel.drop.sheet!!
            assertEquals("the last set, not its drop", 2, sheet.setNumber)
            assertEquals(second.weightKg, sheet.setWeightKg, 0.0)
        }

    @Test
    fun `with a selected set Drop drops from it, with a selected drop from its set`() =
        runTest {
            val first = log(60.0)
            log(80.0)
            val viewModel = viewModel()
            viewModel.onSetClick(first.id)
            viewModel.onDropClick()
            assertEquals(1, viewModel.drop.sheet?.setNumber)
            viewModel.onDropStepSelect(50)
            viewModel.onRepsChange(10.0)
            viewModel.onSaveClick()

            val drop = stored().single { it.isDrop }
            assertEquals(first.id, drop.parentSetId)
            viewModel.onSetClick(drop.id)
            viewModel.onDropClick()
            assertEquals("the drop's set", 1, viewModel.drop.sheet?.setNumber)
        }

    @Test
    fun `the pop-up offers the drop steps of the settings with their weights in kg`() =
        runTest {
            log(60.0)
            val viewModel = viewModel()
            viewModel.onDropClick()
            val sheet = viewModel.drop.sheet!!
            assertEquals(listOf(70, 50, 30), sheet.steps.map { it.percent })
            // 70% of 60 is 42, rounded to the step of 2.5: 42.5.
            assertEquals(listOf(42.5, 30.0, 17.5), sheet.steps.map { it.weightKg })

            settings.setDropSteps(DropSteps.of(listOf(80, 60))!!)
            assertEquals(
                listOf(80, 60),
                viewModel.drop.sheet!!
                    .steps
                    .map { it.percent },
            )
        }

    @Test
    fun `in lb the weights are rounded to the pound step`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            log(UnitConverter.toStoredKilograms(135.0, UnitSystem.IMPERIAL))
            val viewModel = viewModel()
            viewModel.onDropClick()
            val pounds =
                viewModel.drop.sheet!!
                    .steps
                    .map { UnitConverter.toDisplayWeight(it.weightKg, UnitSystem.IMPERIAL) }
            // 94.5 → 95, 67.5 is a tie and rounds down to 65, 40.5 → 40 (steps of 5 lb).
            assertEquals(listOf(95.0, 65.0, 40.0), pounds.map { Math.round(it * 1000) / 1000.0 })
        }

    @Test
    fun `opening and cancelling the pop-up changes nothing`() =
        runTest {
            log(60.0)
            val viewModel = viewModel()
            viewModel.onWeightChange(55.0)
            viewModel.onRepsChange(6.0)
            viewModel.onDropClick()
            assertNotNull(viewModel.drop.sheet)
            viewModel.onDropDismiss()

            val state = viewModel.uiState.value
            assertNull(state.drop.sheet)
            assertNull(state.drop.active)
            assertEquals(55.0, state.weight, 0.0)
            assertEquals(6, state.reps)
            assertEquals(1, stored().size)
        }

    @Test
    fun `a step fills the weight, empties reps and effort, deselects, and puts the form in its drop state`() =
        runTest {
            val set = log(60.0)
            val viewModel = viewModel()
            viewModel.onSetClick(set.id)
            viewModel.onEffortSelect(Effort.of(9))
            viewModel.dropTo(50)

            val state = viewModel.uiState.value
            assertNull(state.drop.sheet)
            assertEquals(DropStateUi(setNumber = 1, setWeightKg = 60.0, percent = 50), state.drop.active)
            assertEquals(30.0, state.weight, 0.0)
            assertEquals(0, state.reps)
            assertNull(state.effort)
            assertNull(state.selectedSetId)
            assertFalse(state.isEditing)
        }

    @Test
    fun `a changed weight is no longer the step's percentage and is saved as that weight`() =
        runTest {
            log(60.0)
            val viewModel = viewModel()
            viewModel.dropTo(50)
            viewModel.onWeightChange(32.5)
            assertNull(viewModel.drop.active?.percent)
            viewModel.onRepsChange(9.0)
            viewModel.onSaveClick()

            val drop = stored().single { it.isDrop }
            assertEquals(32.5, drop.weightKg, 0.0)
            assertNull(drop.dropPercent)
        }

    @Test
    fun `Save drop adds the drop after the set's drops and puts the form back`() =
        runTest {
            val set = log(60.0, reps = 8)
            val viewModel = viewModel()
            viewModel.onWeightChange(60.0)
            viewModel.onRepsChange(8.0)
            viewModel.dropTo(70)
            viewModel.onRepsChange(6.0)
            viewModel.onSaveClick()
            viewModel.dropTo(50)
            viewModel.onRepsChange(5.0)
            viewModel.onSaveClick()

            val sets = stored()
            val drops = sets.filter { it.isDrop }
            assertEquals(listOf(42.5, 30.0), drops.map { it.weightKg })
            assertEquals(listOf(70, 50), drops.map { it.dropPercent })
            assertTrue(drops.all { it.parentSetId == set.id })
            val state = viewModel.uiState.value
            assertNull(state.drop.active)
            assertEquals("the form before Drop", 60.0, state.weight, 0.0)
            assertEquals(8, state.reps)
            // The list shows the chain: one set, its two drops under it.
            assertEquals(listOf(1, 1, 1), state.sets.map { it.number })
            assertEquals(listOf(false, true, true), state.sets.map { it.isDrop })
            assertEquals(
                "a saved drop reacts as a saved set",
                drops,
                automation.saved.map { it.first }.filter { it.isDrop },
            )
        }

    @Test
    fun `Not a drop and Clear put the form back as before Drop, the selection included`() =
        runTest {
            val set = log(60.0)
            val viewModel = viewModel()
            viewModel.onSetClick(set.id)
            viewModel.dropTo(50)
            viewModel.onNotADropClick()
            var state = viewModel.uiState.value
            assertNull(state.drop.active)
            assertEquals(set.id, state.selectedSetId)
            assertEquals(60.0, state.weight, 0.0)
            assertEquals(8, state.reps)

            viewModel.onSetClick(set.id)
            viewModel.onWeightChange(50.0)
            viewModel.onRepsChange(3.0)
            viewModel.dropTo(30)
            viewModel.onClearClick()
            state = viewModel.uiState.value
            assertNull(state.drop.active)
            assertEquals(50.0, state.weight, 0.0)
            assertEquals(3, state.reps)
            assertEquals(1, stored().size)
        }

    @Test
    fun `the pop-up and the drop state survive rotation`() =
        runTest {
            log(60.0)
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.onWeightChange(57.5)
            first.onDropClick()
            assertEquals(1, viewModel(savedState = savedState).drop.sheet?.setNumber)

            first.onDropStepSelect(70)
            val again = viewModel(savedState = savedState)
            assertEquals(70, again.drop.active?.percent)
            assertEquals(42.5, again.uiState.value.weight, 0.0)
            again.onNotADropClick()
            assertEquals("the form before Drop came along", 57.5, again.uiState.value.weight, 0.0)
        }

    @Test
    fun `Save drop jumps to the next member of a superset like a saved set`() =
        runTest {
            log(60.0)
            log(50.0, exercise = row)
            supersets.createSuperset(
                today,
                listOf(bench.id, row.id),
                SupersetSettings("Pair", CategoryRules.palette[0], true),
            )
            val viewModel = viewModel()
            viewModel.dropTo(50)
            assertNull("choosing a step does not jump", viewModel.uiState.value.jump)
            viewModel.onRepsChange(10.0)
            viewModel.onSaveClick()
            assertEquals(
                row.id,
                viewModel.uiState.value.jump
                    ?.exerciseId,
            )
        }

    @Test
    fun `a drop is selected, updated and deleted like a set`() =
        runTest {
            log(60.0)
            val viewModel = viewModel()
            viewModel.dropTo(50)
            viewModel.onRepsChange(10.0)
            viewModel.onSaveClick()
            val drop = stored().single { it.isDrop }

            assertTrue("the effort row is there for a set", viewModel.uiState.value.showEffortRow)
            viewModel.onSetClick(drop.id)
            assertTrue(viewModel.uiState.value.isEditing)
            assertTrue("Drop is there with a selected drop", viewModel.drop.canDrop)
            assertFalse("a drop has no effort row", viewModel.uiState.value.showEffortRow)
            assertTrue("the sets keep their effort marks", viewModel.uiState.value.showEffort)
            viewModel.onRepsChange(12.0)
            viewModel.onUpdateClick()
            assertEquals(12, stored().single { it.isDrop }.reps)

            viewModel.onSetClick(drop.id)
            viewModel.onDeleteClick()
            assertEquals(SetDeletionUi(isDrop = true, drops = 0), viewModel.uiState.value.deletion)
            viewModel.onDeleteConfirm()
            assertEquals(listOf(false), stored().map { it.isDrop })
        }

    @Test
    fun `deleting a set says how many drops go with it and takes them along`() =
        runTest {
            val set = log(60.0)
            val viewModel = viewModel()
            repeat(2) {
                viewModel.dropTo(50)
                viewModel.onRepsChange(10.0)
                viewModel.onSaveClick()
            }
            viewModel.onSetClick(set.id)
            viewModel.onDeleteClick()
            assertTrue(viewModel.uiState.value.isConfirmingDelete)
            assertEquals(SetDeletionUi(isDrop = false, drops = 2), viewModel.uiState.value.deletion)
            viewModel.onDeleteConfirm()
            assertTrue(stored().isEmpty())
        }
}
