package io.github.tobinstultiens.setsmith.feature.log.copy

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyWorkoutUseCase
import io.github.tobinstultiens.setsmith.feature.routines.copyOf
import io.github.tobinstultiens.setsmith.navigation.CopyWorkoutKey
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
 * The copy screen's ViewModel (LOG-08) on fakes: everything ticked at first in the day's order, unticking sets and
 * exercises, changing a set's values for the copy only (bit for bit when unchanged, checked like the Track tab), Copy
 * with what the screen shows, a source that changed meanwhile, and all of it after a restore from the saved state.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CopyWorkoutViewModelTest {
    private val source = LocalDate.of(2026, 11, 30)
    private val target = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val press =
        Exercise(
            id = 2,
            name = "Landmine Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    private val run = Exercise(id = 3, name = "Run", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val settings = FakeSettingsRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, press, run))

    // Stored out of order: the run first, then the press (position 1), then bench (position 0).
    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(
                        id = 7,
                        exerciseId = 3,
                        date = source,
                        order = 1,
                        distanceMetres = 5000.0,
                        distanceUnit = DistanceUnit.KILOMETRES,
                        durationSeconds = 1500,
                        exercisePosition = 2,
                    ),
                    WorkoutSet(
                        id = 5,
                        exerciseId = 2,
                        date = source,
                        order = 1,
                        weightKg = 102.0583,
                        reps = 5,
                        comment = "225 lb",
                        isCompleted = true,
                        exercisePosition = 1,
                    ),
                    WorkoutSet(id = 3, exerciseId = 1, date = source, order = 2, weightKg = 102.5, reps = 3),
                    WorkoutSet(id = 2, exerciseId = 1, date = source, order = 1, weightKg = 100.0, reps = 5),
                    WorkoutSet(id = 9, exerciseId = 1, date = target, order = 1, weightKg = 60.0, reps = 10),
                ),
            initialComments = listOf(WorkoutComment(source, "Heavy day")),
        )
    private val transfers = FakeWorkoutTransferRepository(workouts)
    private val supersets = FakeSupersetRepository(workouts)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): CopyWorkoutViewModel {
        val viewModel =
            CopyWorkoutViewModel(
                savedState,
                settings,
                workouts,
                exercises,
                supersets,
                CopyWorkoutUseCase(transfers, exercises),
                CopyWorkoutKey(source.toString(), target.toString()),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun CopyWorkoutViewModel.state() = uiState.value

    private fun CopyWorkoutViewModel.set(id: Long) = state().exercises.flatMap { it.sets }.single { it.logged.id == id }

    private fun copiesOnTarget() = workouts.allSets.filter { it.date == target && it.id != 9L }

    @Test
    fun `copy recreates a superset of the source on the target, and refuses when it changed meanwhile`() =
        runTest {
            supersets.createSuperset(
                source,
                listOf(bench.id, press.id),
                SupersetSettings("Press pair", CategoryRules.palette[3]),
            )
            val viewModel = viewModel()
            assertEquals(listOf("Press pair"), viewModel.state().sourceSupersets.map { it.name })

            // Renamed after the screen read it: nothing is copied and the message says the source changed.
            val id = workouts.allSupersets.single().id
            transfers.beforeWrite =
                { supersets.updateSuperset(id, SupersetSettings("Renamed", CategoryRules.palette[3])) }
            viewModel.onCopyClick()
            assertEquals(CopyMessage.SOURCE_CHANGED, viewModel.state().message)
            assertTrue(workouts.supersetsOn(target).isEmpty())

            transfers.beforeWrite = {}
            val fresh = viewModel()
            fresh.onExerciseTickToggle(run.id)
            fresh.onCopyClick()
            val copied = workouts.supersetsOn(target).single()
            assertEquals("Renamed", copied.name)
            assertEquals(listOf(bench.id, press.id), copied.exerciseIds)
            assertEquals("the source keeps its own", 1, workouts.supersetsOn(source).size)
        }

    @Test
    fun `every set of the source day is listed ticked, per exercise in the day's order`() =
        runTest {
            val state = viewModel().state()

            assertFalse(state.isLoading)
            assertEquals(listOf("Bench Press", "Landmine Press", "Run"), state.exercises.map { it.name })
            assertEquals(listOf(2L, 3L), state.exercises[0].sets.map { it.logged.id })
            assertEquals(listOf(1, 2), state.exercises[0].sets.map { it.number })
            assertEquals(UnitSystem.IMPERIAL, state.exercises[1].weightUnits)
            assertEquals(4, state.tickedCount)
            assertTrue(state.canCopy)
            assertNull(state.editor)
        }

    @Test
    fun `a drop is listed under its set with its number, ticked with it and counted with it once (EFF-03)`() =
        runTest {
            workouts.addDrop(2, WorkoutSet(exerciseId = 1, date = source, weightKg = 70.0, reps = 8))
            val viewModel = viewModel()
            val drop = viewModel.state().exercises[0].sets[1]

            assertTrue(drop.isDrop)
            assertEquals(
                listOf(1, 1, 2),
                viewModel
                    .state()
                    .exercises[0]
                    .sets
                    .map { it.number },
            )
            assertTrue(drop.isTicked)
            assertEquals("the chain counts once", 4, viewModel.state().tickedCount)

            viewModel.onSetTickChange(2, false)
            assertFalse("the drop follows its set", viewModel.set(drop.logged.id).isTicked)
            assertEquals(3, viewModel.state().tickedCount)

            viewModel.onSetTickChange(2, true)
            viewModel.onCopyClick()
            val copied = copiesOnTarget().filter { it.exerciseId == 1L }
            assertEquals(listOf(100.0, 70.0, 102.5), copied.sortedBy { it.order }.map { it.weightKg })
            assertEquals(1, copied.count { it.isDrop })
        }

    @Test
    fun `sets and whole exercises are unticked and ticked again`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onSetTickChange(3, false)
            assertFalse(viewModel.set(3).isTicked)
            assertFalse(viewModel.state().exercises[0].isAllTicked)
            assertFalse(viewModel.state().exercises[0].isNoneTicked)
            assertEquals(3, viewModel.state().tickedCount)

            // Partly ticked: the exercise's box ticks all of it; all ticked: it unticks all of it.
            viewModel.onExerciseTickToggle(1)
            assertTrue(viewModel.state().exercises[0].isAllTicked)
            viewModel.onExerciseTickToggle(1)
            assertTrue(viewModel.state().exercises[0].isNoneTicked)

            viewModel.onExerciseTickToggle(2)
            viewModel.onExerciseTickToggle(3)
            assertEquals(0, viewModel.state().tickedCount)
            assertFalse("nothing ticked, nothing to copy", viewModel.state().canCopy)
            viewModel.onCopyClick()
            assertTrue(transfers.copyRequests.isEmpty())
        }

    @Test
    fun `a set's values are changed for the copy only and the source is never written`() =
        runTest {
            val viewModel = viewModel()
            val before = workouts.allSets

            viewModel.onSetClick(2)
            val editor = viewModel.state().editor!!
            assertEquals(1, editor.number)
            assertEquals("Bench Press", editor.exerciseName)
            assertEquals(100.0, editor.weight, 0.0)
            assertEquals(5, editor.reps)
            viewModel.onWeightChange(97.5)
            viewModel.onRepsChange(6.0)
            viewModel.onEditorDone()

            assertNull(viewModel.state().editor)
            assertTrue(viewModel.set(2).isChanged)
            assertEquals(SetValues(weightKg = 97.5, reps = 6), viewModel.set(2).values)
            assertEquals(before, workouts.allSets)

            // "As logged" takes the change back.
            viewModel.onSetClick(2)
            assertEquals(97.5, viewModel.state().editor!!.weight, 0.0)
            viewModel.onEditorReset()
            assertFalse(viewModel.set(2).isChanged)
            assertEquals(SetValues.of(viewModel.set(2).logged), viewModel.set(2).values)
        }

    @Test
    fun `a pound value opened and closed unchanged keeps the stored kilograms bit for bit`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onSetClick(5)
            assertEquals(225.0, viewModel.state().editor!!.weight, 0.0)
            viewModel.onWeightChange(225.0)
            viewModel.onEditorDone()

            assertFalse(viewModel.set(5).isChanged)
            viewModel.onCopyClick()
            val copy = copiesOnTarget().single { it.exerciseId == 2L }
            assertEquals(102.0583.toRawBits(), copy.weightKg.toRawBits())
        }

    @Test
    fun `values without anything above zero cannot be used, as on the Track tab`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onSetClick(7)
            viewModel.onDistanceChange(0.0)
            viewModel.onDurationChange(0)

            assertEquals(SetError.EMPTY, viewModel.state().editor!!.error)
            assertFalse(viewModel.state().editor!!.canSave)
            viewModel.onEditorDone()
            assertFalse("nothing was taken over", viewModel.set(7).isChanged)

            viewModel.onDistanceUnitChange(DistanceUnit.MILES)
            viewModel.onDistanceChange(3.0)
            viewModel.onEditorDone()
            assertEquals(DistanceUnit.MILES, viewModel.set(7).values.distanceUnit)
            assertEquals(4828.03, viewModel.set(7).values.distanceMetres, 0.01)
        }

    @Test
    fun `copy adds the ticked sets with their values to the target and then the screen is finished`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onSetTickChange(3, false)
            viewModel.onExerciseTickToggle(3)
            viewModel.onSetClick(2)
            viewModel.onWeightChange(97.5)
            viewModel.onEditorDone()

            viewModel.onCopyClick()

            assertTrue(viewModel.state().isFinished)
            val copies = copiesOnTarget()
            assertEquals(listOf(1L, 2L), copies.map { it.exerciseId })
            assertEquals(listOf(97.5, 102.0583), copies.map { it.weightKg })
            assertEquals("after the target's own bench set", 2, copies[0].order)
            assertTrue(copies.none { it.isCompleted || it.comment.isNotEmpty() || it.parentSetId != null })
            assertNull("the workout comment is not copied", workouts.observeWorkoutComment(target).first())
            assertEquals(source, transfers.copyRequests.single().source)
            assertEquals(
                listOf(2L, 3L, 5L, 7L),
                transfers.copyRequests
                    .single()
                    .seen
                    .map { it.id },
            )
        }

    @Test
    fun `a source changed since it was shown copies nothing, says so, and the screen shows it as it is now`() =
        runTest {
            val viewModel = viewModel()
            transfers.beforeWrite = { workouts.deleteSet(3) }

            viewModel.onCopyClick()

            assertEquals(CopyMessage.SOURCE_CHANGED, viewModel.state().message)
            assertFalse(viewModel.state().isFinished)
            assertTrue(copiesOnTarget().isEmpty())
            assertEquals(
                listOf(2L),
                viewModel
                    .state()
                    .exercises[0]
                    .sets
                    .map { it.logged.id },
            )
            viewModel.onMessageShown()
            assertNull(viewModel.state().message)

            transfers.beforeWrite = {}
            viewModel.onCopyClick()
            assertTrue(viewModel.state().isFinished)
            assertEquals(3, copiesOnTarget().size)
        }

    @Test
    fun `a source day without sets shows that and offers no copy`() =
        runTest {
            for (id in listOf(2L, 3L, 5L, 7L)) workouts.deleteSet(id)

            val state = viewModel().state()

            assertTrue(state.isSourceEmpty)
            assertFalse(state.canCopy)
        }

    @Test
    fun `ticks, changed values and the open editor with its fields survive a restore`() =
        runTest {
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onSetTickChange(3, false)
            viewModel.onExerciseTickToggle(3)
            viewModel.onSetClick(5)
            viewModel.onWeightChange(230.0)
            viewModel.onEditorDone()
            viewModel.onSetClick(2)
            viewModel.onRepsChange(8.0)

            val restored = viewModel(copyOf(savedState))

            assertEquals(viewModel.state(), restored.state())
            assertFalse(restored.set(3).isTicked)
            assertTrue(restored.state().exercises[2].isNoneTicked)
            assertTrue(restored.set(5).isChanged)
            // 230 lb stored as the Track tab stores it.
            assertEquals(
                UnitConverter.toStoredKilograms(230.0, UnitSystem.IMPERIAL).toRawBits(),
                restored
                    .set(5)
                    .values.weightKg
                    .toRawBits(),
            )
            assertEquals(2L, restored.state().editor?.setId)
            assertEquals(8, restored.state().editor?.reps)
        }

    @Test
    fun `changed values are kept exactly through the saved state`() {
        val edits =
            mapOf(
                2L to SetValues(weightKg = 102.0583, reps = 5),
                7L to SetValues(distanceMetres = 4828.032, distanceUnit = DistanceUnit.MILES, durationSeconds = 1500),
            )
        assertEquals(edits, CopyEdits.decode(CopyEdits.encode(edits)))
        assertEquals(emptyMap<Long, SetValues>(), CopyEdits.decode(""))
        assertEquals(emptyMap<Long, SetValues>(), CopyEdits.decode("x,1,2"))
    }
}
