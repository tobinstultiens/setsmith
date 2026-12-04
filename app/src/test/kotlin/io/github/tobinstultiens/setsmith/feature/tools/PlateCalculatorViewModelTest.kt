package io.github.tobinstultiens.setsmith.feature.tools

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateCount
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateResult
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakePlateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.navigation.PlateCalculatorKey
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

/** The plate calculator's state (TLS-03) with the fakes and the real calculator. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlateCalculatorViewModelTest {
    private val squat = Exercise(id = 1, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val press =
        Exercise(
            id = 2,
            name = "Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    private val settings = FakeSettingsRepository()
    private val exercises = FakeExerciseRepository(listOf(squat, press))
    private val plates = FakePlateRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        key: PlateCalculatorKey = PlateCalculatorKey(squat.id, 100.0),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): PlateCalculatorViewModel {
        val viewModel = PlateCalculatorViewModel(key, savedState, settings, exercises, plates)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun PlateCalculatorViewModel.loaded() = uiState.value.result as PlateResult.Loaded

    @Test
    fun `the weight of the training screen is the target and the default bar of the exercise's unit is used`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals("Squat", state.exerciseName)
            assertEquals(100.0, state.target, 0.0)
            assertEquals(20.0, state.bar, 0.0)
            assertEquals(BarSource.DEFAULT, state.barSource)
            assertEquals(50.0, state.heaviestPlate, 0.0)
            val result = state.result as PlateResult.Loaded
            // 40 kg a side: 25 + 15 (two plates, the heaviest first).
            assertEquals(listOf(25.0 to 1, 15.0 to 1), result.plates.map { it.weight to it.count })
            assertTrue(result.isExact)
        }

    @Test
    fun `a pound exercise uses the pound plates and the 45 lb bar, whatever the app unit`() =
        runTest {
            val state = viewModel(PlateCalculatorKey(press.id, 135.0)).uiState.value

            assertEquals(UnitSystem.IMPERIAL, state.unitSystem)
            assertEquals(45.0, state.bar, 0.0)
            assertEquals(
                listOf(
                    PlateCount(
                        45.0,
                        1,
                        plates.all
                            .first {
                                it.weight == 45.0
                            }.color,
                    ),
                ),
                (state.result as PlateResult.Loaded).plates,
            )
        }

    @Test
    fun `without an exercise the app's unit and its default bar are used`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            settings.setDefaultBarWeight(UnitSystem.IMPERIAL, 35.0)
            val viewModel = viewModel(PlateCalculatorKey())

            assertNull(viewModel.uiState.value.exerciseName)
            assertEquals(0.0, viewModel.uiState.value.target, 0.0)
            assertNull("no target, no result", viewModel.uiState.value.result)
            viewModel.onTargetChange(135.0)
            assertEquals(35.0, viewModel.uiState.value.bar, 0.0)
            // 50 lb a side: 45 + 5.
            assertEquals(listOf(45.0, 5.0), viewModel.loaded().plates.map { it.weight })
            assertFalse("nothing to store it on", viewModel.uiState.value.canSaveBar)
        }

    @Test
    fun `an unreachable weight shows the closest lower one and the remainder, below and at the bar their own`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onTargetChange(100.3)
            assertEquals(100.0, viewModel.loaded().loaded, 0.0)
            assertEquals(0.3, viewModel.loaded().remainder, 1e-9)

            viewModel.onTargetChange(15.0)
            assertEquals(PlateResult.BelowBar(bar = 20.0, shortBy = 5.0), viewModel.uiState.value.result)
            viewModel.onTargetChange(20.0)
            assertEquals(PlateResult.BarOnly(bar = 20.0), viewModel.uiState.value.result)
        }

    @Test
    fun `switching plates off or limiting them changes the result at once`() =
        runTest {
            val viewModel = viewModel()
            val fifteen = plates.all.first { it.unit == UnitSystem.METRIC && it.weight == 15.0 }

            plates.updatePlate(fifteen.copy(isEnabled = false))
            // 40 kg a side without 15s: 20 + 20.
            assertEquals(listOf(20.0 to 2), viewModel.loaded().plates.map { it.weight to it.count })

            val twenty = plates.all.first { it.unit == UnitSystem.METRIC && it.weight == 20.0 }
            plates.updatePlate(twenty.copy(quantity = 3))
            // One 20 a side left: 25 + 10 + 5.
            assertEquals(listOf(25.0, 10.0, 5.0), viewModel.loaded().plates.map { it.weight })
        }

    @Test
    fun `a typed bar is used, stored for this exercise only, and the default can be restored`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onBarChange(15.0)
            assertEquals(BarSource.TYPED, viewModel.uiState.value.barSource)
            assertTrue(viewModel.uiState.value.canSaveBar)
            assertNull("not stored yet", exercises.getExercise(squat.id)!!.barWeightKg)
            // 42.5 a side: 25 + 15 + 2.5.
            assertEquals(42.5, viewModel.loaded().perSide, 0.0)

            viewModel.onUseBarForExercise()
            assertEquals(15.0, exercises.getExercise(squat.id)!!.barWeightKg!!, 0.0)
            assertNull("only that exercise", exercises.getExercise(press.id)!!.barWeightKg)
            assertEquals(BarSource.EXERCISE, viewModel.uiState.value.barSource)
            assertEquals(15.0, viewModel.uiState.value.bar, 0.0)
            assertFalse(viewModel.uiState.value.canSaveBar)
            assertTrue(viewModel.uiState.value.canResetBar)

            // Opened again for the exercise: its own bar.
            assertEquals(15.0, viewModel().uiState.value.bar, 0.0)
            // Another exercise keeps the default.
            assertEquals(45.0, viewModel(PlateCalculatorKey(press.id, 135.0)).uiState.value.bar, 0.0)

            viewModel.onUseDefaultBar()
            assertNull(exercises.getExercise(squat.id)!!.barWeightKg)
            assertEquals(BarSource.DEFAULT, viewModel.uiState.value.barSource)
            assertEquals(20.0, viewModel.uiState.value.bar, 0.0)
        }

    @Test
    fun `a pound bar is stored in kilograms and reads back as the same number of pounds`() =
        runTest {
            val viewModel = viewModel(PlateCalculatorKey(press.id, 135.0))

            viewModel.onBarChange(35.0)
            viewModel.onUseBarForExercise()

            val stored = exercises.getExercise(press.id)!!.barWeightKg!!
            assertEquals(35.0, UnitConverter.toDisplayWeight(stored, UnitSystem.IMPERIAL), 0.0)
            assertEquals(35.0, viewModel.uiState.value.bar, 0.0)
        }

    @Test
    fun `the target and a typed bar survive the app being killed`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.onTargetChange(142.5)
            first.onBarChange(25.0)

            val restored =
                viewModel(
                    PlateCalculatorKey(squat.id, 100.0),
                    SavedStateHandle(
                        savedState.keys().associateWith {
                            savedState.get<Any>(it)
                        },
                    ),
                )

            assertEquals(142.5, restored.uiState.value.target, 0.0)
            assertEquals(25.0, restored.uiState.value.bar, 0.0)
            assertEquals(BarSource.TYPED, restored.uiState.value.barSource)
        }

    @Test
    fun `the default bar of the settings is followed`() =
        runTest {
            val viewModel = viewModel()
            settings.setDefaultBarWeight(UnitSystem.METRIC, 15.0)

            assertEquals(15.0, viewModel.uiState.value.bar, 0.0)
            assertEquals(15.0, settings.defaultBarWeight(UnitSystem.METRIC).first(), 0.0)
        }
}
