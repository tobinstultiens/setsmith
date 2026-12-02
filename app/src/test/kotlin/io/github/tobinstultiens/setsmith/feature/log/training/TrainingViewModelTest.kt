package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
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

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val running = Exercise(id = 2, name = "Running", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, running))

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
                saveSet = SaveSetUseCase(workouts),
                updateSet = UpdateSetUseCase(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        weightKg: Double,
        reps: Int,
        date: LocalDate = today,
    ) = workouts.addSet(WorkoutSet(exerciseId = bench.id, date = date, weightKg = weightKg, reps = reps))

    private suspend fun storedSets() = workouts.observeSetsOn(today, bench.id).first()

    @Test
    fun `with no history the fields start empty`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals("Bench Press", state.exerciseName)
            assertEquals(0.0, state.weight, 0.0)
            assertEquals(0, state.reps)
            assertFalse(state.canSave)
            assertTrue(state.sets.isEmpty())
        }

    @Test
    fun `with no sets today the fields take the first set of the most recent earlier workout`() =
        runTest {
            log(50.0, 10, today.minusDays(9))
            log(80.0, 8, today.minusDays(3))
            log(90.0, 3, today.minusDays(3))

            val state = viewModel().uiState.value

            assertEquals(80.0, state.weight, 0.0)
            assertEquals(8, state.reps)
            assertTrue(state.canSave)
        }

    @Test
    fun `typing sets the fields and save adds a set that keeps the values`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onWeightChange(82.5)
            viewModel.onRepsChange(6.0)
            viewModel.onSaveClick()

            val state = viewModel.uiState.value
            assertEquals(listOf(1), state.sets.map { it.number })
            assertEquals(82.5, storedSets().single().weightKg, 0.0)
            assertEquals(6, storedSets().single().reps)
            assertEquals(82.5, state.weight, 0.0)
            assertEquals(6, state.reps)
        }

    @Test
    fun `saving twice with the same values gives two sets`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightChange(80.0)
            viewModel.onRepsChange(8.0)

            viewModel.onSaveClick()
            viewModel.onSaveClick()

            assertEquals(
                listOf(1, 2),
                viewModel.uiState.value.sets
                    .map { it.number },
            )
            assertEquals(listOf(80.0, 80.0), storedSets().map { it.weightKg })
        }

    @Test
    fun `an empty entry cannot be saved but zero weight with reps can`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onSaveClick()
            assertTrue(storedSets().isEmpty())
            assertFalse(viewModel.uiState.value.canSave)

            viewModel.onRepsChange(12.0)
            assertTrue(viewModel.uiState.value.canSave)
            viewModel.onSaveClick()
            assertEquals(0.0, storedSets().single().weightKg, 0.0)
        }

    @Test
    fun `reps are whole numbers`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRepsChange(8.4)
            assertEquals(8, viewModel.uiState.value.reps)
            viewModel.onRepsChange(-3.0)
            assertEquals(0, viewModel.uiState.value.reps)
        }

    @Test
    fun `the increment follows the unit system`() =
        runTest {
            assertEquals(2.5, viewModel().uiState.value.weightIncrement, 0.0)

            settings.setUnitSystem(UnitSystem.IMPERIAL)
            assertEquals(5.0, viewModel().uiState.value.weightIncrement, 0.0)

            settings.setWeightIncrement(UnitSystem.IMPERIAL, 10.0)
            assertEquals(10.0, viewModel().uiState.value.weightIncrement, 0.0)
        }

    @Test
    fun `selecting a set loads its values and tapping it again deselects it`() =
        runTest {
            val first = log(80.0, 8)
            log(85.0, 5)
            val viewModel = viewModel()

            viewModel.onSetClick(first.id)
            val selected = viewModel.uiState.value
            assertEquals(first.id, selected.selectedSetId)
            assertTrue(selected.isEditing)
            assertEquals(80.0, selected.weight, 0.0)
            assertEquals(8, selected.reps)

            viewModel.onSetClick(first.id)
            val deselected = viewModel.uiState.value
            assertNull(deselected.selectedSetId)
            assertFalse(deselected.isEditing)
        }

    @Test
    fun `update rewrites the selected set, keeps its number and deselects`() =
        runTest {
            val first = log(80.0, 8)
            log(85.0, 5)
            val viewModel = viewModel()
            viewModel.onSetClick(first.id)

            viewModel.onWeightChange(82.5)
            viewModel.onRepsChange(6.0)
            viewModel.onUpdateClick()

            val state = viewModel.uiState.value
            assertNull(state.selectedSetId)
            assertEquals(listOf(82.5, 85.0), storedSets().map { it.weightKg })
            assertEquals(listOf(6, 5), storedSets().map { it.reps })
            assertEquals(listOf(first.id), storedSets().take(1).map { it.id })
            assertEquals(2, state.sets.size)
        }

    @Test
    fun `delete asks first, then removes the selected set and keeps the fields`() =
        runTest {
            val first = log(80.0, 8)
            val second = log(85.0, 5)
            val viewModel = viewModel()
            viewModel.onSetClick(first.id)

            viewModel.onDeleteClick()
            assertTrue(viewModel.uiState.value.isConfirmingDelete)
            viewModel.onDeleteDismiss()
            assertFalse(viewModel.uiState.value.isConfirmingDelete)
            assertEquals(2, storedSets().size)

            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()

            val state = viewModel.uiState.value
            assertEquals(listOf(second.id), storedSets().map { it.id })
            assertEquals(listOf(second.id), state.sets.map { it.set.id })
            assertEquals(listOf(1), state.sets.map { it.number })
            assertNull(state.selectedSetId)
            assertFalse(state.isConfirmingDelete)
            assertEquals(80.0, state.weight, 0.0)
        }

    @Test
    fun `deleting the last set removes the exercise from the day`() =
        runTest {
            val only = log(80.0, 8)
            val viewModel = viewModel()
            viewModel.onSetClick(only.id)

            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()

            assertTrue(
                viewModel.uiState.value.sets
                    .isEmpty(),
            )
            assertTrue(workouts.observeSetsOn(today).first().isEmpty())
        }

    @Test
    fun `clear empties the fields`() =
        runTest {
            log(80.0, 8, today.minusDays(1))
            val viewModel = viewModel()
            assertEquals(80.0, viewModel.uiState.value.weight, 0.0)

            viewModel.onClearClick()

            val state = viewModel.uiState.value
            assertEquals(0.0, state.weight, 0.0)
            assertEquals(0, state.reps)
            assertFalse(state.canSave)
        }

    @Test
    fun `imperial shows pounds and a weight typed in pounds comes back as the same number`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val viewModel = viewModel()

            for (pounds in listOf(225.0, 132.5, 2.5)) {
                viewModel.onWeightChange(pounds)
                viewModel.onRepsChange(5.0)
                viewModel.onSaveClick()
            }

            // Reload the way a new screen would: select each stored set and read the weight the field shows.
            val shown =
                storedSets().map { set ->
                    val reloaded = viewModel()
                    reloaded.onSetClick(set.id)
                    reloaded.uiState.value.weight
                }
            assertEquals(listOf(225.0, 132.5, 2.5), shown)
            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.unitSystem)
        }

    @Test
    fun `updating only the reps of a set shown in pounds does not move its stored kilograms`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val set = log(102.058331, 8)
            val viewModel = viewModel()
            viewModel.onSetClick(set.id)

            viewModel.onRepsChange(9.0)
            viewModel.onUpdateClick()

            assertEquals(102.058331, workouts.getSet(set.id)!!.weightKg, 0.0)
            assertEquals(9, workouts.getSet(set.id)!!.reps)
        }

    @Test
    fun `typed values and the selected set survive the screen being recreated`() =
        runTest {
            val first = log(80.0, 8)
            val savedState = SavedStateHandle()
            val before = viewModel(savedState = savedState)
            before.onSetClick(first.id)
            before.onWeightChange(97.5)
            before.onRepsChange(3.0)

            val after = viewModel(savedState = savedState).uiState.value

            assertEquals(first.id, after.selectedSetId)
            assertEquals(97.5, after.weight, 0.0)
            assertEquals(3, after.reps)
        }

    @Test
    fun `an exercise of another type is reported so the screen can say it is not available`() =
        runTest {
            val state = viewModel(running).uiState.value

            assertEquals(ExerciseType.DISTANCE_AND_TIME, state.exerciseType)
            assertEquals("Running", state.exerciseName)
        }
}
