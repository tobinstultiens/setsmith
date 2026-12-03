package io.github.tobinstultiens.setsmith.feature.tools

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.navigation.SetCalculatorKey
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation

/** The set calculator's state (TLS-02) over the fixture dataset, with the fakes and the real use case. */
@OptIn(ExperimentalCoroutinesApi::class)
class SetCalculatorViewModelTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val bench = FixtureDataset.benchPress
    private val squat = FixtureDataset.squat
    private val settings = FakeSettingsRepository()
    private var workouts = FakeWorkoutRepository(FixtureDataset.sets)
    private var exercises = FakeExerciseRepository(FixtureDataset.exercises, sharedWorkouts = workouts)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun useRepositories(
        all: List<Exercise>,
        sets: List<WorkoutSet> = emptyList(),
    ) {
        workouts = FakeWorkoutRepository(sets)
        exercises = FakeExerciseRepository(all, sharedWorkouts = workouts)
    }

    private fun TestScope.viewModel(
        exercise: Exercise = bench,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): SetCalculatorViewModel {
        val viewModel =
            SetCalculatorViewModel(
                key = SetCalculatorKey(exercise.id, day.toString()),
                savedState = savedState,
                settings = settings,
                exercises = exercises,
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `it starts with the best estimated 1RM of the exercise as the maximum`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals("Bench press", state.exerciseName)
            // 90 kg x 4 of the fixture dataset: 98.189 shown as 98.19.
            assertEquals(98.19, state.maximum, 0.0)
            assertEquals(98.19, state.bestEstimate!!, 0.0)
            assertEquals(90.0, state.heaviest!!, 0.0)
            assertEquals(
                listOf(50, 55, 60, 65, 70, 75, 80, 85, 90, 95, 100).map { it.toDouble() },
                state.rows.map { it.percent },
            )
        }

    @Test
    fun `one tap fills the maximum from either source, and the rows follow`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onUseHeaviest()
            assertEquals(90.0, viewModel.uiState.value.maximum, 0.0)
            assertEquals(
                45.0,
                viewModel.uiState.value.rows
                    .first { it.percent == 50.0 }
                    .weight,
                0.0,
            )

            viewModel.onUseBestEstimate()
            assertEquals(98.19, viewModel.uiState.value.maximum, 0.0)
            // 98.19 x 0.75 = 73.6425
            assertEquals(
                73.64,
                viewModel.uiState.value.rows
                    .first { it.percent == 75.0 }
                    .weight,
                0.0,
            )
        }

    @Test
    fun `a typed maximum is used as it is`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMaximumChange(100.0)
            assertEquals(
                75.0,
                viewModel.uiState.value.rows
                    .first { it.percent == 75.0 }
                    .weight,
                0.0,
            )
        }

    @Test
    fun `an exercise without data has both sources disabled and starts empty`() =
        runTest {
            useRepositories(listOf(bench))
            val state = viewModel().uiState.value

            assertNull(state.bestEstimate)
            assertNull(state.heaviest)
            assertEquals(0.0, state.maximum, 0.0)
            assertTrue(state.rows.isEmpty())
        }

    @Test
    fun `tapping a disabled source changes nothing`() =
        runTest {
            useRepositories(listOf(bench))
            val viewModel = viewModel()
            viewModel.onMaximumChange(80.0)

            viewModel.onUseBestEstimate()
            viewModel.onUseHeaviest()

            assertEquals(80.0, viewModel.uiState.value.maximum, 0.0)
        }

    @Test
    fun `only bodyweight sets leave both sources disabled`() =
        runTest {
            useRepositories(
                listOf(bench),
                listOf(WorkoutSet(id = 1, exerciseId = bench.id, date = day.minusDays(1), weightKg = 0.0, reps = 12)),
            )
            val state = viewModel().uiState.value
            assertNull(state.bestEstimate)
            assertNull(state.heaviest)
        }

    @Test
    fun `the rounding choice applies to every row and to the custom row`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMaximumChange(73.26)
            viewModel.onCustomPercentChange(87.5)

            viewModel.onRoundingChange(RoundingStep.NONE)
            assertEquals(
                64.1,
                viewModel.uiState.value.customRow!!
                    .weight,
                0.01,
            )
            viewModel.onRoundingChange(RoundingStep.FIVE)
            assertEquals(
                65.0,
                viewModel.uiState.value.customRow!!
                    .weight,
                0.0,
            )
            assertEquals(
                35.0,
                viewModel.uiState.value.rows
                    .first { it.percent == 50.0 }
                    .weight,
                0.0,
            )
            viewModel.onRoundingChange(RoundingStep.TEN)
            assertEquals(
                60.0,
                viewModel.uiState.value.customRow!!
                    .weight,
                0.0,
            )
            viewModel.onRoundingChange(RoundingStep.TWO_AND_A_HALF)
            assertEquals(
                65.0,
                viewModel.uiState.value.customRow!!
                    .weight,
                0.0,
            )
            assertEquals(
                37.5,
                viewModel.uiState.value.rows
                    .first { it.percent == 50.0 }
                    .weight,
                0.0,
            )
        }

    @Test
    fun `the custom percentage is a row from 1 to 200 and flagged outside it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMaximumChange(100.0)
            assertNull(viewModel.uiState.value.customRow)
            assertFalse(viewModel.uiState.value.isCustomInvalid)

            viewModel.onCustomPercentChange(150.0)
            assertEquals(
                150.0,
                viewModel.uiState.value.customRow!!
                    .weight,
                0.0,
            )
            viewModel.onCustomPercentChange(1.0)
            assertEquals(
                1.0,
                viewModel.uiState.value.customRow!!
                    .weight,
                0.0,
            )
            viewModel.onCustomPercentChange(200.5)
            assertNull(viewModel.uiState.value.customRow)
            assertTrue(viewModel.uiState.value.isCustomInvalid)
            viewModel.onCustomPercentChange(0.5)
            assertTrue(viewModel.uiState.value.isCustomInvalid)
        }

    @Test
    fun `an lb exercise in a metric app shows lb, and 100 at 75 percent is 75`() =
        runTest {
            val state = viewModel(squat).uiState.value
            assertEquals(UnitSystem.IMPERIAL, state.unitSystem)
            // 255 lb x 3 of the fixture dataset: 270.01 lb, heaviest 255 lb.
            assertEquals(270.01, state.maximum, 0.0)
            assertEquals(255.0, state.heaviest!!, 0.0)
            assertEquals(5.0, state.weightIncrement, 0.0)

            val viewModel = viewModel(squat)
            viewModel.onMaximumChange(100.0)
            assertEquals(
                75.0,
                viewModel.uiState.value.rows
                    .first { it.percent == 75.0 }
                    .weight,
                0.0,
            )
        }

    @Test
    fun `adding two rows stores the chosen numbers on the open day in order, in kg and in lb`() =
        runTest {
            useRepositories(listOf(bench))
            val viewModel = viewModel()
            viewModel.onMaximumChange(100.0)
            viewModel.onRowClick(SetCalculatorRows.standard(75.0))
            viewModel.onAddRepsChange(5.0)
            viewModel.onAddToWorkout()
            viewModel.onAddedShown()
            viewModel.onRowClick(SetCalculatorRows.standard(80.0))
            viewModel.onAddToWorkout()

            assertEquals(listOf(1, 2), workouts.allSets.map { it.order })
            assertEquals(listOf(day, day), workouts.allSets.map { it.date })
            assertEquals(listOf(75.0, 80.0), workouts.allSets.map { it.weightKg })
            assertEquals(
                80.0,
                viewModel.uiState.value.added!!
                    .weight,
                0.0,
            )
        }

    @Test
    fun `in an lb exercise the chosen number is what the Track tab shows back`() =
        runTest {
            useRepositories(listOf(squat.copy(weightUnit = ExerciseWeightUnit.POUNDS)))
            val viewModel = viewModel(squat)
            viewModel.onMaximumChange(100.0)
            viewModel.onRowClick(SetCalculatorRows.standard(75.0))
            viewModel.onAddRepsChange(8.0)

            viewModel.onAddToWorkout()

            val stored = workouts.allSets.single().weightKg
            assertEquals(UnitConverter.toStoredKilograms(75.0, UnitSystem.IMPERIAL), stored, 0.0)
            assertEquals(75.0, UnitConverter.toDisplayWeight(stored, UnitSystem.IMPERIAL), 0.0)
        }

    @Test
    fun `a custom row can be added, an invalid one cannot`() =
        runTest {
            useRepositories(listOf(bench))
            val viewModel = viewModel()
            viewModel.onMaximumChange(100.0)
            viewModel.onCustomPercentChange(87.5)
            viewModel.onRowClick(SetCalculatorRows.CUSTOM)
            viewModel.onAddRepsChange(3.0)
            assertTrue(viewModel.uiState.value.canAdd)

            viewModel.onAddToWorkout()
            assertEquals(87.5, workouts.allSets.single().weightKg, 0.0)

            viewModel.onCustomPercentChange(300.0)
            assertNull(viewModel.uiState.value.selectedWeight)
            assertFalse(viewModel.uiState.value.canAdd)
        }

    @Test
    fun `a set added from the calculator that is a record is marked, and the maximum sources follow the new set`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMaximumChange(110.0)
            viewModel.onRowClick(SetCalculatorRows.standard(100.0))
            viewModel.onAddRepsChange(1.0)

            viewModel.onAddToWorkout()

            val added = workouts.allSets.last()
            assertEquals(110.0, added.weightKg, 0.0)
            assertTrue(added.isPersonalRecord)
            assertTrue(
                viewModel.uiState.value.added!!
                    .isNewRecord,
            )
            assertEquals(110.0, viewModel.uiState.value.heaviest!!, 0.0)
        }

    @Test
    fun `reps are needed before a row can be added`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onRowClick(SetCalculatorRows.standard(70.0))
            assertFalse(viewModel.uiState.value.canAdd)
            viewModel.onAddToWorkout()
            assertEquals(FixtureDataset.sets.size, workouts.allSets.size)
        }

    @Test
    fun `a time exercise cannot add sets`() =
        runTest {
            val state = viewModel(FixtureDataset.plank).uiState.value
            assertFalse(state.canAddSets)
        }

    @Test
    fun `the inputs, the chosen row and the message come back from the saved state`() =
        runTest {
            val saved = SavedStateHandle()
            val first = viewModel(savedState = saved)
            first.onUseHeaviest()
            first.onCustomPercentChange(87.5)
            first.onRowClick(SetCalculatorRows.standard(60.0))
            first.onAddRepsChange(6.0)
            first.onAddToWorkout()

            val restored = viewModel(savedState = saved).uiState.value

            assertEquals(90.0, restored.maximum, 0.0)
            assertEquals(87.5, restored.customPercent, 0.0)
            assertEquals(SetCalculatorRows.standard(60.0), restored.selectedRow)
            assertEquals(54.0, restored.selectedWeight!!, 0.0)
            assertEquals(6, restored.addReps)
            assertEquals(54.0, restored.added!!.weight, 0.0)
            // The saved maximum is not replaced by the best estimate again.
            assertEquals(90.0, restored.maximum, 0.0)
        }

    @Test
    fun `the weight steps by the exercise's own increment in its unit, else by the app's (EXR-03)`() =
        runTest {
            val ownIncrement = squat.copy(weightIncrementKg = UnitConverter.toStoredKilograms(2.5, UnitSystem.IMPERIAL))
            useRepositories(listOf(bench.copy(weightIncrementKg = 1.25), ownIncrement))

            assertEquals(2.5, viewModel(ownIncrement).uiState.value.weightIncrement, 1e-9)
            assertEquals(1.25, viewModel(bench).uiState.value.weightIncrement, 0.0)
        }
}
