package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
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

/**
 * Planned sets on the training screen (EFF-06): the form standing on the next planned set by itself, Save making it
 * done with the form's values (changed or not, with and without effort) and moving on, the last one, Clear, a planned
 * row tapped (Save, Drop off, Delete) and tapped again, Drop in each case, "Mark sets complete" and rotation.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelPlannedTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 2, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, row))
    private val supersets = FakeSupersetRepository(workouts)
    private val automation = FakeSetAutomation()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(bench.id, today.toString()),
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
                completeSet = completeSetUseCase(workouts, automation, exercises),
                restTimerTools = restTimerTools(),
                addDrop = AddDropUseCase(workouts, settings, automation),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, automation),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, automation),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun add(
        kg: Double,
        planned: Boolean,
        reps: Int = 8,
        exercise: Exercise = bench,
    ) = workouts.addSet(
        WorkoutSet(exerciseId = exercise.id, date = today, weightKg = kg, reps = reps, isPlanned = planned),
    )

    /** Three planned sets of 60, 62.5 and 65 kg, as "Log all" leaves them. */
    private suspend fun threePlanned() = listOf(add(60.0, true), add(62.5, true), add(65.0, true))

    private suspend fun stored() = workouts.observeSetsOn(today, bench.id).first()

    private val TrainingViewModel.state get() = uiState.value

    @Test
    fun `the form stands on the first planned set by itself, with its values and Save, Drop and Clear`() =
        runTest {
            val (first) = threePlanned()

            val viewModel = viewModel()

            assertEquals(first.id, viewModel.state.standingSetId)
            assertNull("nothing is selected by hand", viewModel.state.selectedSetId)
            assertFalse(viewModel.state.isEditing)
            assertFalse(viewModel.state.isPlannedSelected)
            assertTrue(viewModel.state.hasPlannedSets)
            assertEquals(60.0, viewModel.state.weight, 0.0)
            assertEquals(8, viewModel.state.reps)
            assertFalse("no done set to drop from", viewModel.state.drop.canDrop)
        }

    @Test
    fun `Save with the values unchanged makes that set done and moves on to the next planned set`() =
        runTest {
            val (first, second) = threePlanned()
            val viewModel = viewModel()

            viewModel.onSaveClick()

            assertEquals(listOf(false, true, true), stored().map { it.isPlanned })
            assertEquals(3, stored().size)
            assertEquals(60.0, stored().first { it.id == first.id }.weightKg!!, 0.0)
            assertEquals(second.id, viewModel.state.standingSetId)
            assertEquals(62.5, viewModel.state.weight, 0.0)
            assertTrue("a done set to drop from now", viewModel.state.drop.canDrop)
            assertEquals("the rest timer and workout timer react", 1, automation.saved.size)
        }

    @Test
    fun `Save with changed values and an effort stores them on the planned set`() =
        runTest {
            val (first) = threePlanned()
            val viewModel = viewModel()

            viewModel.onWeightChange(57.5)
            viewModel.onRepsChange(10.0)
            viewModel.onEffortSelect(Effort.of(9))
            viewModel.onSaveClick()

            val done = stored().first { it.id == first.id }
            assertFalse(done.isPlanned)
            assertEquals(57.5, done.weightKg!!, 0.0)
            assertEquals(10, done.reps)
            assertEquals(Effort.of(9), done.effort)
            assertNull("the effort row is cleared for the next set", viewModel.state.effort)
            assertEquals(3, stored().size)
        }

    @Test
    fun `Save without an effort while Track effort is off leaves the effort alone`() =
        runTest {
            settings.setTrackEffort(false)
            val (first) = threePlanned()
            val viewModel = viewModel()

            viewModel.onSaveClick()

            assertNull(stored().first { it.id == first.id }.effort)
            assertFalse(stored().first { it.id == first.id }.isPlanned)
        }

    @Test
    fun `after the last planned set the form adds sets and keeps the saved values`() =
        runTest {
            threePlanned()
            val viewModel = viewModel()

            repeat(3) { viewModel.onSaveClick() }

            assertTrue(stored().none { it.isPlanned })
            assertNull(viewModel.state.standingSetId)
            assertFalse(viewModel.state.hasPlannedSets)
            assertEquals(65.0, viewModel.state.weight, 0.0)

            viewModel.onSaveClick()
            assertEquals("a fourth set is added", 4, stored().size)
            assertEquals(listOf(60.0, 62.5, 65.0, 65.0), stored().map { it.weightKg })
        }

    @Test
    fun `Clear empties the fields and the form stays on that planned set`() =
        runTest {
            val (first) = threePlanned()
            val viewModel = viewModel()

            viewModel.onClearClick()

            assertEquals(0.0, viewModel.state.weight, 0.0)
            assertEquals(0, viewModel.state.reps)
            assertEquals(first.id, viewModel.state.standingSetId)
            assertFalse("empty fields cannot be saved", viewModel.state.canSave)
            assertTrue(stored().all { it.isPlanned })
        }

    @Test
    fun `Drop standing by itself drops from the last done set`() =
        runTest {
            val done = add(80.0, planned = false)
            threePlanned()
            val viewModel = viewModel()

            assertTrue(viewModel.state.drop.canDrop)
            viewModel.onDropClick()
            // The pop-up names the done set: set 1 of 80 kg.
            assertEquals(
                1,
                viewModel.state.drop.sheet
                    ?.setNumber,
            )
            assertEquals(
                80.0,
                viewModel.state.drop.sheet!!
                    .setWeightKg,
                0.0,
            )
            assertTrue(stored().any { it.id == done.id })
        }

    @Test
    fun `a planned row tapped gives Save, Drop off and Delete, and tapped again the form goes back to the plan`() =
        runTest {
            add(80.0, planned = false)
            val (first, _, third) = threePlanned()
            val viewModel = viewModel()

            viewModel.onSetClick(third.id)

            assertEquals(third.id, viewModel.state.selectedSetId)
            assertTrue(viewModel.state.isPlannedSelected)
            assertFalse("not Update and Delete of a done set", viewModel.state.isEditing)
            assertFalse("Drop is off for a planned set", viewModel.state.drop.canDrop)
            assertEquals(65.0, viewModel.state.weight, 0.0)

            viewModel.onSetClick(third.id)

            assertNull(viewModel.state.selectedSetId)
            assertEquals(first.id, viewModel.state.standingSetId)
            assertEquals(60.0, viewModel.state.weight, 0.0)
            assertTrue("Drop drops from the done set again", viewModel.state.drop.canDrop)
        }

    @Test
    fun `Save on a planned row tapped makes that one done, and the form goes back to the plan`() =
        runTest {
            val (first, _, third) = threePlanned()
            val viewModel = viewModel()

            viewModel.onSetClick(third.id)
            viewModel.onSaveClick()

            assertEquals(listOf(true, true, false), stored().map { it.isPlanned })
            assertNull(viewModel.state.selectedSetId)
            assertEquals(first.id, viewModel.state.standingSetId)
        }

    @Test
    fun `Delete on a planned row asks first, then removes it and the form goes back to the plan`() =
        runTest {
            val (first, second) = threePlanned()
            val viewModel = viewModel()

            viewModel.onSetClick(first.id)
            viewModel.onDeleteClick()
            assertTrue(viewModel.state.isConfirmingDelete)
            viewModel.onDeleteConfirm()

            assertEquals(listOf(second.id), stored().take(1).map { it.id })
            assertEquals(2, stored().size)
            assertEquals(second.id, viewModel.state.standingSetId)
            assertEquals(62.5, viewModel.state.weight, 0.0)
        }

    @Test
    fun `a done set selected behaves as before and letting go of it goes back to the plan`() =
        runTest {
            val done = add(80.0, planned = false)
            val (first) = threePlanned()
            val viewModel = viewModel()

            viewModel.onSetClick(done.id)
            assertTrue(viewModel.state.isEditing)
            assertFalse(viewModel.state.isPlannedSelected)
            assertTrue(viewModel.state.drop.canDrop)
            viewModel.onWeightChange(82.5)
            viewModel.onUpdateClick()

            assertEquals(82.5, stored().first { it.id == done.id }.weightKg!!, 0.0)
            assertTrue("updating never touches planned sets", stored().drop(1).all { it.isPlanned })
            assertNull(viewModel.state.selectedSetId)
            assertEquals(first.id, viewModel.state.standingSetId)
            assertEquals(60.0, viewModel.state.weight, 0.0)
        }

    @Test
    fun `ticking a planned set with Mark sets complete makes it done with its values and ticks it`() =
        runTest {
            settings.setMarkSetsComplete(true)
            val (first, second) = threePlanned()
            val viewModel = viewModel()

            viewModel.onSetCompletedChange(second.id, isCompleted = true)

            val ticked = stored().first { it.id == second.id }
            assertFalse(ticked.isPlanned)
            assertTrue(ticked.isCompleted)
            assertEquals(62.5, ticked.weightKg!!, 0.0)
            assertEquals("the form still stands on the first planned set", first.id, viewModel.state.standingSetId)
            assertNull("planned sets are left: no next exercise yet", viewModel.state.nextExerciseQuestion)
            assertEquals(1, automation.ticked.size)
        }

    @Test
    fun `auto select next set does not select a planned set, the form stands on it`() =
        runTest {
            settings.setMarkSetsComplete(true)
            settings.setAutoSelectNextSet(true)
            val done = add(80.0, planned = false)
            val (first) = threePlanned()
            val viewModel = viewModel()

            viewModel.onSetCompletedChange(done.id, isCompleted = true)

            assertNull(viewModel.state.selectedSetId)
            assertEquals(first.id, viewModel.state.standingSetId)
        }

    @Test
    fun `saving the last planned set of a superset member jumps as any saved set`() =
        runTest {
            add(60.0, planned = true)
            add(40.0, planned = false, exercise = row)
            supersets.createSuperset(
                today,
                listOf(bench.id, row.id),
                SupersetSettings("Pair", CategoryRules.palette[0], true),
            )
            val viewModel = viewModel()

            viewModel.onSaveClick()

            assertEquals(row.id, viewModel.state.jump?.exerciseId)
        }

    @Test
    fun `the planned set the form stands on and its changed fields survive rotation`() =
        runTest {
            val (_, second) = threePlanned()
            val savedState = SavedStateHandle()
            val first = viewModel(savedState)
            first.onSaveClick()
            first.onWeightChange(70.0)

            val restored = viewModel(savedState)

            assertEquals(second.id, restored.state.standingSetId)
            assertEquals("the typed weight is kept, not reloaded", 70.0, restored.state.weight, 0.0)
            restored.onSaveClick()
            assertEquals(70.0, stored().first { it.id == second.id }.weightKg!!, 0.0)
        }
}
