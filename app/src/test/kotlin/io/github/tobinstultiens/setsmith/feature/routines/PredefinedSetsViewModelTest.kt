package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.SavePredefinedSetUseCase
import io.github.tobinstultiens.setsmith.navigation.RoutineExerciseKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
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

@OptIn(ExperimentalCoroutinesApi::class)
class PredefinedSetsViewModelTest {
    private val bench = Exercise(id = 10, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 11, name = "Running", categoryId = 1, type = ExerciseType.DISTANCE_AND_TIME)
    private val curl =
        Exercise(
            id = 12,
            name = "Curl",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )

    private val exercises = FakeExerciseRepository(listOf(bench, run, curl))
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)
    private val routines = FakeRoutineRepository(exerciseExists = { id -> id in listOf(10L, 11L, 12L) })
    private val day =
        runBlocking {
            val routine = routines.addRoutine(Routine(name = "Upper"))
            routines.addDay(routine, "A")!!.also { routines.addExercisesToDay(it, listOf(10, 11, 12)) }
        }
    private val entries = runBlocking { routines.observeDayExercises(day).first().map { it.id } }
    private val benchEntry = entries[0]
    private val runEntry = entries[1]
    private val curlEntry = entries[2]

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        entry: Long = benchEntry,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): PredefinedSetsViewModel {
        val viewModel =
            PredefinedSetsViewModel(
                RoutineExerciseKey(entry),
                routines,
                routines,
                routines,
                routines,
                exercises,
                settings,
                SavePredefinedSetUseCase(routines, settings),
                savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun valuesOf(entry: Long) = routines.observePredefinedSets(entry).first().map { it.values }

    @Test
    fun `without sets the fields start blank and add stores a blank set`() =
        runTest {
            val viewModel = viewModel()
            val state = viewModel.uiState.value

            assertFalse(state.isLoading)
            assertEquals("Bench Press", state.exerciseName)
            assertEquals(PredefinedSetEntryUi(), state.entry)

            viewModel.onAdd()

            assertEquals(listOf(PredefinedSetValues.Blank), valuesOf(benchEntry))
        }

    @Test
    fun `add and update store the fields as they were at the tap, not an edit typed while the write waits`() =
        runTest {
            // Writes wait in the queue until the test lets them run, as they do behind an earlier write on a device.
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.onWeightChange(100.0)
            viewModel.onRepsChange(5.0)
            viewModel.onAdd()
            viewModel.onRepsChange(3.0)
            advanceUntilIdle()
            assertEquals(listOf(PredefinedSetValues(100.0, 5)), valuesOf(benchEntry))

            viewModel.onSetClick(
                routines
                    .observePredefinedSets(benchEntry)
                    .first()
                    .single()
                    .id,
            )
            viewModel.onRepsChange(8.0)
            viewModel.onUpdate()
            viewModel.onRepsChange(1.0)
            advanceUntilIdle()
            assertEquals(listOf(PredefinedSetValues(100.0, 8)), valuesOf(benchEntry))
        }

    @Test
    fun `the fields start with the last set and add repeats it`() =
        runTest {
            routines.addPredefinedSet(benchEntry, PredefinedSetValues(weightKg = 60.0, reps = 10))
            routines.addPredefinedSet(benchEntry, PredefinedSetValues(weightKg = 80.0))
            val viewModel = viewModel()

            assertEquals(PredefinedSetEntryUi(weight = 80.0), viewModel.uiState.value.entry)
            viewModel.onAdd()

            assertEquals(
                listOf(
                    PredefinedSetValues(weightKg = 60.0, reps = 10),
                    PredefinedSetValues(weightKg = 80.0),
                    PredefinedSetValues(weightKg = 80.0),
                ),
                valuesOf(benchEntry),
            )
        }

    @Test
    fun `selecting a set loads it, an emptied field updates it to blank and a second tap deselects`() =
        runTest {
            val id = routines.addPredefinedSet(benchEntry, PredefinedSetValues(weightKg = 100.0, reps = 5))!!
            routines.addPredefinedSet(benchEntry, PredefinedSetValues(reps = 8))
            val viewModel = viewModel()

            viewModel.onSetClick(id)
            assertEquals(id, viewModel.uiState.value.selectedId)
            assertEquals(PredefinedSetEntryUi(weight = 100.0, reps = 5), viewModel.uiState.value.entry)
            viewModel.onWeightChange(null)
            viewModel.onUpdate()

            assertNull(viewModel.uiState.value.selectedId)
            assertEquals(listOf(PredefinedSetValues(reps = 5), PredefinedSetValues(reps = 8)), valuesOf(benchEntry))

            viewModel.onSetClick(id)
            viewModel.onSetClick(id)
            assertNull(viewModel.uiState.value.selectedId)
        }

    @Test
    fun `clear empties every field`() =
        runTest {
            routines.addPredefinedSet(benchEntry, PredefinedSetValues(weightKg = 100.0, reps = 5))
            val viewModel = viewModel()

            viewModel.onClear()

            assertEquals(PredefinedSetEntryUi(), viewModel.uiState.value.entry)
        }

    @Test
    fun `delete asks first and then deletes the selected set only`() =
        runTest {
            val keep = routines.addPredefinedSet(benchEntry, PredefinedSetValues(reps = 1))!!
            val delete = routines.addPredefinedSet(benchEntry, PredefinedSetValues(reps = 2))!!
            val viewModel = viewModel()

            viewModel.onDeleteClick()
            assertFalse("nothing selected", viewModel.uiState.value.confirmingDelete)
            viewModel.onSetClick(delete)
            viewModel.onDeleteClick()
            assertTrue(viewModel.uiState.value.confirmingDelete)
            viewModel.onDismissDelete()
            assertEquals(2, valuesOf(benchEntry).size)

            viewModel.onDeleteClick()
            viewModel.onConfirmDelete()

            assertEquals(listOf(keep), routines.observePredefinedSets(benchEntry).first().map { it.id })
            assertNull(viewModel.uiState.value.selectedId)
            assertFalse(viewModel.uiState.value.confirmingDelete)
        }

    @Test
    fun `a drop is stored as one reorder and a move action moves one place`() =
        runTest {
            val a = routines.addPredefinedSet(benchEntry, PredefinedSetValues(reps = 1))!!
            val b = routines.addPredefinedSet(benchEntry, PredefinedSetValues(reps = 2))!!
            val c = routines.addPredefinedSet(benchEntry, PredefinedSetValues(reps = 3))!!
            val viewModel = viewModel()
            routines.reorders.clear()

            viewModel.onReorder(listOf(c, a, b))
            assertEquals(
                listOf(c, a, b),
                viewModel.uiState.value.sets
                    .map { it.id },
            )
            assertEquals(1, routines.reorders.size)

            viewModel.onMove(b, -1)
            assertEquals(
                listOf(c, b, a),
                viewModel.uiState.value.sets
                    .map { it.id },
            )
            // The first set cannot move up: nothing is written.
            viewModel.onMove(c, -1)
            assertEquals(2, routines.reorders.size)
        }

    @Test
    fun `a pound exercise is entered and shown in pounds and stored in kilograms`() =
        runTest {
            val viewModel = viewModel(curlEntry)
            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.weightUnits)

            viewModel.onWeightChange(45.0)
            viewModel.onRepsChange(12.0)
            viewModel.onAdd()

            val stored = valuesOf(curlEntry).single()
            assertEquals(UnitConverter.toStoredKilograms(45.0, UnitSystem.IMPERIAL), stored.weightKg!!, 0.0)
            assertEquals(12, stored.reps)
            assertEquals(45.0, viewModel.uiState.value.entry.weight!!, 0.0)
        }

    @Test
    fun `a distance keeps its unit, a unit change keeps the number and only the type's fields are stored`() =
        runTest {
            val viewModel = viewModel(runEntry)

            viewModel.onDistanceChange(5.0)
            viewModel.onDistanceUnitChange(DistanceUnit.MILES)
            viewModel.onDurationChange(1500)
            // A weight never reaches a distance and time exercise's set.
            viewModel.onWeightChange(20.0)
            viewModel.onAdd()

            assertEquals(
                PredefinedSetEntryUi(
                    weight = 20.0,
                    distance = 5.0,
                    distanceUnit = DistanceUnit.MILES,
                    durationSeconds = 1500,
                ),
                viewModel.uiState.value.entry,
            )
            assertEquals(
                listOf(
                    PredefinedSetValues(
                        distanceMetres = 8046.72,
                        distanceUnit = DistanceUnit.MILES,
                        durationSeconds = 1500,
                    ),
                ),
                valuesOf(runEntry),
            )

            // The distance emptied: blank, the unit kept for the field.
            viewModel.onDistanceChange(null)
            viewModel.onAdd()
            assertEquals(PredefinedSetValues(durationSeconds = 1500), valuesOf(runEntry)[1])
            assertEquals(DistanceUnit.MILES, viewModel.uiState.value.entry.distanceUnit)
        }

    @Test
    fun `an open edit survives the app being killed and is not overwritten by the last set`() =
        runTest {
            val id = routines.addPredefinedSet(benchEntry, PredefinedSetValues(weightKg = 100.0, reps = 5))!!
            routines.addPredefinedSet(benchEntry, PredefinedSetValues(reps = 8))
            val savedState = SavedStateHandle()
            val before = viewModel(savedState = savedState)
            before.onSetClick(id)
            before.onRepsChange(null)
            before.onWeightChange(102.5)

            val after = viewModel(savedState = copyOf(savedState))

            assertEquals(id, after.uiState.value.selectedId)
            assertEquals(PredefinedSetEntryUi(weight = 102.5), after.uiState.value.entry)
            after.onUpdate()
            assertEquals(PredefinedSetValues(weightKg = 102.5), valuesOf(benchEntry)[0])
        }

    @Test
    fun `the screen finishes once the routine exercise is removed, and writes nothing after`() =
        runTest {
            val viewModel = viewModel()

            routines.removeExerciseFromDay(benchEntry)
            viewModel.onAdd()

            assertTrue(viewModel.uiState.value.isFinished)
            assertEquals(emptyList<PredefinedSetValues>(), valuesOf(benchEntry))
        }
}
