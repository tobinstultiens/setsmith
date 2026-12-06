package io.github.tobinstultiens.setsmith.feature.tools

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.navigation.OneRepMaxCalculatorKey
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** The 1RM calculator's state (TLS-02) with the fakes and the real calculations and use case. */
@OptIn(ExperimentalCoroutinesApi::class)
class OneRepMaxCalculatorViewModelTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val plank = Exercise(id = 2, name = "Plank", categoryId = 1, type = ExerciseType.TIME)
    private val settings = FakeSettingsRepository()
    private var workouts = FakeWorkoutRepository()
    private var exercises = FakeExerciseRepository(listOf(bench, plank), sharedWorkouts = workouts)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun useRepositories(
        all: List<Exercise>,
        sets: List<WorkoutSet> = emptyList(),
    ) {
        workouts = FakeWorkoutRepository(sets)
        exercises = FakeExerciseRepository(all, sets, sharedWorkouts = workouts)
    }

    private fun TestScope.viewModel(
        key: OneRepMaxCalculatorKey = OneRepMaxCalculatorKey(bench.id, day.toString()),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): OneRepMaxCalculatorViewModel {
        val viewModel =
            OneRepMaxCalculatorViewModel(
                key = key,
                savedState = savedState,
                settings = settings,
                exercises = exercises,
                workouts = workouts,
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun set(
        id: Long,
        weightKg: Double,
        reps: Int,
        date: LocalDate = day,
        order: Int = 1,
    ) = WorkoutSet(id = id, exerciseId = bench.id, date = date, order = order, weightKg = weightKg, reps = reps)

    @Test
    fun `59 kg times 8 gives 73_26 and 32 kg times 12 gives 44_8, the values of the reference app`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onWeightChange(59.0)
            viewModel.onRepsChange(8.0)
            assertEquals(
                73.26,
                viewModel.uiState.value.result!!
                    .oneRepMax,
                0.0,
            )

            viewModel.onWeightChange(32.0)
            viewModel.onRepsChange(12.0)
            assertEquals(
                44.8,
                viewModel.uiState.value.result!!
                    .oneRepMax,
                0.0,
            )
        }

    @Test
    fun `the table lists 2RM to 15RM and one rep gives the weight itself`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightChange(59.0)
            viewModel.onRepsChange(8.0)

            val table =
                viewModel.uiState.value.result!!
                    .table
            assertEquals((2..15).toList(), table.map { it.reps })
            // Brzycki solved for the weight: 73.2555 x (1.0278 - 0.0278 x 5) = 65.11
            assertEquals(65.11, table.first { it.reps == 5 }.weightKg, 0.0)

            viewModel.onRepsChange(1.0)
            assertEquals(
                59.0,
                viewModel.uiState.value.result!!
                    .oneRepMax,
                0.0,
            )
        }

    @Test
    fun `empty or zero input gives no result`() =
        runTest {
            val viewModel = viewModel()
            assertFalse(viewModel.uiState.value.isLoading)
            assertNull(viewModel.uiState.value.result)

            viewModel.onWeightChange(60.0)
            assertNull(viewModel.uiState.value.result)
            viewModel.onRepsChange(5.0)
            assertNotNull(viewModel.uiState.value.result)
            viewModel.onWeightChange(0.0)
            assertNull(viewModel.uiState.value.result)
        }

    @Test
    fun `reps above 15 are accepted and stop at the maximum`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightChange(70.0)
            viewModel.onRepsChange(16.0)
            assertEquals(
                107.33,
                viewModel.uiState.value.result!!
                    .oneRepMax,
                0.0,
            )

            viewModel.onRepsChange(5_000.0)
            assertEquals(100, viewModel.uiState.value.reps)
        }

    @Test
    fun `the fields start with the selected set, otherwise the last set of the day, otherwise empty`() =
        runTest {
            useRepositories(
                listOf(bench, plank),
                listOf(
                    set(1, 60.0, 8, order = 1),
                    set(2, 80.0, 3, order = 2),
                    set(3, 100.0, 1, date = day.minusDays(7)),
                ),
            )

            val selected = viewModel(OneRepMaxCalculatorKey(bench.id, day.toString(), setId = 1)).uiState.value
            assertEquals(60.0, selected.weight, 0.0)
            assertEquals(8, selected.reps)

            val last = viewModel().uiState.value
            assertEquals(80.0, last.weight, 0.0)
            assertEquals(3, last.reps)

            val empty = viewModel(OneRepMaxCalculatorKey(bench.id, day.plusDays(1).toString())).uiState.value
            assertEquals(0.0, empty.weight, 0.0)
            assertEquals(0, empty.reps)
            assertNull(empty.result)
        }

    @Test
    fun `the day's last set is never a drop, a drop after it is skipped (EFF-03)`() =
        runTest {
            useRepositories(
                listOf(bench, plank),
                listOf(
                    set(1, 60.0, 8, order = 1),
                    set(2, 80.0, 3, order = 2),
                    set(3, 50.0, 10, order = 3).copy(parentSetId = 2, setType = SetType.DROP),
                ),
            )

            val last = viewModel().uiState.value
            assertEquals(80.0, last.weight, 0.0)
            assertEquals(3, last.reps)
        }

    @Test
    fun `with a drop selected the calculator starts from the drop's set (EFF-03)`() =
        runTest {
            useRepositories(
                listOf(bench, plank),
                listOf(
                    set(1, 60.0, 8, order = 1),
                    set(2, 80.0, 3, order = 2),
                    set(3, 50.0, 10, order = 3).copy(parentSetId = 1, setType = SetType.DROP),
                ),
            )

            val fromDrop = viewModel(OneRepMaxCalculatorKey(bench.id, day.toString(), setId = 3)).uiState.value
            assertEquals(60.0, fromDrop.weight, 0.0)
            assertEquals(8, fromDrop.reps)
        }

    @Test
    fun `an lb exercise in a metric app shows and calculates in lb`() =
        runTest {
            val squat = bench.copy(weightUnit = ExerciseWeightUnit.POUNDS)
            useRepositories(
                listOf(squat),
                listOf(set(1, UnitConverter.toStoredKilograms(225.0, UnitSystem.IMPERIAL), 5)),
            )
            val viewModel = viewModel()

            val state = viewModel.uiState.value
            assertEquals(UnitSystem.IMPERIAL, state.unitSystem)
            assertEquals(225.0, state.weight, 0.0)
            assertEquals(5, state.reps)
            // Calculated on the number shown: 225 / (1.0278 - 0.0278 x 5) = 253.15, not converted through kg.
            assertEquals(253.15, state.result!!.oneRepMax, 0.0)
            assertEquals(5.0, state.weightIncrement, 0.0)
        }

    @Test
    fun `the rounding choice is stored, shared, and applies to the results`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightChange(59.0)
            viewModel.onRepsChange(8.0)

            viewModel.onRoundingChange(RoundingStep.TWO_AND_A_HALF)

            val state = viewModel.uiState.value
            assertEquals(RoundingStep.TWO_AND_A_HALF, state.rounding)
            assertEquals(72.5, state.result!!.oneRepMax, 0.0)
            assertTrue(state.result!!.table.all { it.weightKg % 2.5 == 0.0 })
        }

    @Test
    fun `a chosen row needs reps before it can be added, and only exercises with weight and reps can add`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightChange(59.0)
            viewModel.onRepsChange(8.0)
            assertTrue(viewModel.uiState.value.canAddSets)
            assertFalse(viewModel.uiState.value.canAdd)

            viewModel.onRowClick(5)
            assertEquals(5, viewModel.uiState.value.selectedReps)
            assertFalse(viewModel.uiState.value.canAdd)
            viewModel.onAddRepsChange(5.0)
            assertTrue(viewModel.uiState.value.canAdd)

            viewModel.onRowClick(5)
            assertNull(viewModel.uiState.value.selectedReps)

            val timeOnly = viewModel(OneRepMaxCalculatorKey(plank.id, day.toString())).uiState.value
            assertFalse(timeOnly.canAddSets)
        }

    @Test
    fun `adding a row stores the chosen number on the open day after the existing sets, and says so once`() =
        runTest {
            useRepositories(listOf(bench), listOf(set(1, 50.0, 5, order = 1)))
            val viewModel = viewModel()
            viewModel.onWeightChange(59.0)
            viewModel.onRepsChange(8.0)
            val rowWeight =
                viewModel.uiState.value.result!!
                    .table
                    .first { it.reps == 5 }
                    .weightKg
            viewModel.onRowClick(5)
            viewModel.onAddRepsChange(5.0)

            viewModel.onAddToWorkout()

            val added = workouts.allSets.last()
            assertEquals(day, added.date)
            assertEquals(bench.id, added.exerciseId)
            assertEquals(2, added.order)
            assertEquals(rowWeight, added.weightKg, 0.0)
            assertEquals(5, added.reps)
            assertEquals(
                5,
                viewModel.uiState.value.added!!
                    .reps,
            )
            assertEquals(
                rowWeight,
                viewModel.uiState.value.added!!
                    .weight,
                0.0,
            )
            // The calculator stays as it was, ready for the next set.
            assertEquals(59.0, viewModel.uiState.value.weight, 0.0)

            viewModel.onAddedShown()
            assertNull(viewModel.uiState.value.added)

            viewModel.onAddRepsChange(3.0)
            viewModel.onAddToWorkout()
            assertEquals(3, workouts.allSets.size)
            assertEquals(3, workouts.allSets.last().order)
        }

    @Test
    fun `in an lb exercise the stored kilograms are the converted number, which shows back as the chosen number`() =
        runTest {
            val squat = bench.copy(weightUnit = ExerciseWeightUnit.POUNDS)
            useRepositories(listOf(squat))
            val viewModel = viewModel()
            viewModel.onWeightChange(225.0)
            viewModel.onRepsChange(1.0)
            viewModel.onRowClick(1)
            viewModel.onAddRepsChange(1.0)

            viewModel.onAddToWorkout()

            val added = workouts.allSets.single()
            assertEquals(UnitConverter.toStoredKilograms(225.0, UnitSystem.IMPERIAL), added.weightKg, 0.0)
            assertEquals(225.0, UnitConverter.toDisplayWeight(added.weightKg, UnitSystem.IMPERIAL), 0.0)
        }

    @Test
    fun `a set added from the calculator that is a record is marked and the message says so`() =
        runTest {
            useRepositories(FixtureDataset.exercises, FixtureDataset.sets)
            val viewModel = viewModel(OneRepMaxCalculatorKey(FixtureDataset.benchPress.id, day.toString()))
            viewModel.onWeightChange(100.0)
            viewModel.onRepsChange(1.0)
            viewModel.onRowClick(1)
            viewModel.onAddRepsChange(1.0)

            viewModel.onAddToWorkout()

            val added = workouts.allSets.last()
            assertEquals(100.0, added.weightKg, 0.0)
            assertTrue(added.isPersonalRecord)
            assertTrue(
                viewModel.uiState.value.added!!
                    .isNewRecord,
            )
        }

    @Test
    fun `with record tracking off the message does not announce a record, though the set stays marked`() =
        runTest {
            settings.setTrackPersonalRecords(false)
            val viewModel = viewModel()
            viewModel.onWeightChange(100.0)
            viewModel.onRepsChange(1.0)
            viewModel.onRowClick(1)
            viewModel.onAddRepsChange(1.0)

            viewModel.onAddToWorkout()

            assertTrue(workouts.allSets.single().isPersonalRecord)
            assertFalse(
                viewModel.uiState.value.added!!
                    .isNewRecord,
            )
        }

    @Test
    fun `the inputs, the chosen row and the message come back from the saved state`() =
        runTest {
            val saved = SavedStateHandle()
            val first = viewModel(savedState = saved)
            first.onWeightChange(59.0)
            first.onRepsChange(8.0)
            first.onRowClick(4)
            first.onAddRepsChange(4.0)
            first.onAddToWorkout()

            val restored = viewModel(savedState = saved).uiState.value

            assertEquals(59.0, restored.weight, 0.0)
            assertEquals(8, restored.reps)
            assertEquals(4, restored.selectedReps)
            assertEquals(4, restored.addReps)
            assertEquals(73.26, restored.result!!.oneRepMax, 0.0)
            assertEquals(4, restored.added!!.reps)
        }

    @Test
    fun `the message is not shown again once it was shown, also after a restore`() =
        runTest {
            val saved = SavedStateHandle()
            val first = viewModel(savedState = saved)
            first.onWeightChange(59.0)
            first.onRepsChange(8.0)
            first.onRowClick(1)
            first.onAddRepsChange(1.0)
            first.onAddToWorkout()
            first.onAddedShown()

            assertNull(viewModel(savedState = saved).uiState.value.added)
        }

    @Test
    fun `the weight steps by the exercise's own increment in its unit, else by the app's (EXR-03)`() =
        runTest {
            useRepositories(
                listOf(
                    bench.copy(
                        weightUnit = ExerciseWeightUnit.POUNDS,
                        weightIncrementKg = UnitConverter.toStoredKilograms(2.5, UnitSystem.IMPERIAL),
                    ),
                ),
            )
            assertEquals(2.5, viewModel().uiState.value.weightIncrement, 1e-9)

            useRepositories(listOf(bench))
            assertEquals(2.5, viewModel().uiState.value.weightIncrement, 0.0)
            useRepositories(listOf(bench.copy(weightIncrementKg = 1.25)))
            assertEquals(1.25, viewModel().uiState.value.weightIncrement, 0.0)
        }
}
