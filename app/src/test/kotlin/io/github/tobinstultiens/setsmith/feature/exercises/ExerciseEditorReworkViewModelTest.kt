package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.IncrementError
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimeError
import io.github.tobinstultiens.setsmith.core.domain.calc.SetField
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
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

/** The rework of the exercise editor (UI-14): the toggles, the short form of a new exercise and the Defaults. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseEditorReworkViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = 0)
    private val bench =
        Exercise(
            id = 1,
            name = "Barbell Bench Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightIncrementKg = 1.25,
            restSeconds = 120,
            defaultGraph = GraphMetric.ESTIMATED_ONE_REP_MAX,
            isFavourite = true,
        )
    private val plank = Exercise(id = 2, name = "Plank", categoryId = 1, type = ExerciseType.REPS_AND_TIME)
    private val categories = FakeCategoryRepository(listOf(chest))
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC, initialLastRestSeconds = 150)
    private val exercises =
        FakeExerciseRepository(
            initial = listOf(bench, plank),
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = LocalDate.of(2026, 1, 15), weightKg = 100.0, reps = 5),
                    WorkoutSet(id = 2, exerciseId = 1, date = LocalDate.of(2026, 1, 16), weightKg = 90.0, reps = 6),
                ),
        )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        key: ExerciseEditorKey = ExerciseEditorKey(),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): ExerciseEditorViewModel {
        val viewModel =
            ExerciseEditorViewModel(
                key = key,
                exercises = exercises,
                orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings),
                settings = settings,
                saveExercise = SaveExerciseUseCase(exercises, categories, settings, FakeGoalRepository(exercises)),
                saveCategory = SaveCategoryUseCase(categories),
                savedState = savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun TestScope.edit(
        exercise: Exercise,
        savedState: SavedStateHandle = SavedStateHandle(),
    ) = viewModel(ExerciseEditorKey(exerciseId = exercise.id), savedState)

    @Test
    fun `the toggles change the type and a third replaces the one chosen earlier`() =
        runTest {
            val viewModel = viewModel()
            val state = { viewModel.uiState.value }
            assertEquals(listOf(SetField.WEIGHT, SetField.REPS), state().measures)

            viewModel.onMeasureToggle(SetField.DISTANCE)
            assertEquals(ExerciseType.REPS_AND_DISTANCE, state().type)
            assertEquals(listOf(SetField.REPS, SetField.DISTANCE), state().measures)

            viewModel.onMeasureToggle(SetField.WEIGHT)
            assertEquals(ExerciseType.WEIGHT_AND_DISTANCE, state().type)
            assertEquals(listOf(SetField.DISTANCE, SetField.WEIGHT), state().measures)

            viewModel.onMeasureToggle(SetField.DISTANCE)
            assertEquals(ExerciseType.WEIGHT, state().type)
            // The last one cannot be turned off.
            viewModel.onMeasureToggle(SetField.WEIGHT)
            assertEquals(ExerciseType.WEIGHT, state().type)
            viewModel.onMeasureToggle(SetField.TIME)
            assertEquals(ExerciseType.WEIGHT_AND_TIME, state().type)
        }

    @Test
    fun `the order of choice survives rotation and starts over when the type is set directly`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.onMeasureToggle(SetField.TIME)
            first.onMeasureToggle(SetField.WEIGHT)
            assertEquals(listOf(SetField.TIME, SetField.WEIGHT), first.uiState.value.measures)

            val second = viewModel(savedState = savedState)
            assertEquals(listOf(SetField.TIME, SetField.WEIGHT), second.uiState.value.measures)
            second.onMeasureToggle(SetField.REPS)
            assertEquals(listOf(SetField.WEIGHT, SetField.REPS), second.uiState.value.measures)

            second.onTypeChange(ExerciseType.DISTANCE_AND_TIME)
            assertEquals(listOf(SetField.DISTANCE, SetField.TIME), second.uiState.value.measures)
        }

    @Test
    fun `a loaded exercise shows its measures in the type's order and how many sets are logged as what`() =
        runTest {
            val state = edit(bench).uiState.value
            assertEquals(listOf(SetField.WEIGHT, SetField.REPS), state.measures)
            assertEquals(2, state.loggedSets)
            assertEquals(ExerciseType.WEIGHT_AND_REPS, state.storedType)

            val plankState = edit(plank).uiState.value
            assertEquals(listOf(SetField.REPS, SetField.TIME), plankState.measures)
            assertEquals(0, plankState.loggedSets)
            assertEquals(0, viewModel().uiState.value.loggedSets)
        }

    @Test
    fun `changing the toggles of an exercise with sets asks first when saving, and one without does not`() =
        runTest {
            val withSets = edit(bench)
            withSets.onMeasureToggle(SetField.WEIGHT)
            assertEquals(ExerciseType.REPS, withSets.uiState.value.type)
            // Still the stored type for the line under the toggles.
            assertEquals(ExerciseType.WEIGHT_AND_REPS, withSets.uiState.value.storedType)
            withSets.save()
            assertNotNull(withSets.uiState.value.typeChange)
            assertFalse(withSets.uiState.value.isFinished)
            assertEquals(ExerciseType.WEIGHT_AND_REPS, exercises.getExercise(bench.id)!!.type)
            withSets.confirmTypeChange()
            assertTrue(withSets.uiState.value.isFinished)
            assertEquals(ExerciseType.REPS, exercises.getExercise(bench.id)!!.type)

            val withoutSets = edit(plank)
            withoutSets.onMeasureToggle(SetField.DISTANCE)
            withoutSets.save()
            assertNull(withoutSets.uiState.value.typeChange)
            assertTrue(withoutSets.uiState.value.isFinished)
            assertEquals(ExerciseType.DISTANCE_AND_TIME, exercises.getExercise(2)!!.type)
        }

    @Test
    fun `a new exercise is saved with the app's defaults for step, graph and favourite`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("Cable Crunch")
            viewModel.onMeasureToggle(SetField.DISTANCE)
            viewModel.save()

            val stored = exercises.getExercise(3)!!
            assertEquals(ExerciseType.REPS_AND_DISTANCE, stored.type)
            assertNull(stored.weightIncrementKg)
            assertNull(stored.defaultGraph)
            assertFalse(stored.isFavourite)
            assertNull(stored.restSeconds)
            assertEquals(ExerciseWeightUnit.APP_DEFAULT, stored.weightUnit)
        }

    @Test
    fun `the favourite star is saved with the form`() =
        runTest {
            val viewModel = edit(bench)
            assertTrue(viewModel.uiState.value.isFavourite)
            viewModel.onFavouriteChange(false)
            assertFalse(viewModel.uiState.value.isFavourite)
            assertTrue(exercises.getExercise(bench.id)!!.isFavourite)
            viewModel.save()
            assertFalse(exercises.getExercise(bench.id)!!.isFavourite)
        }

    @Test
    fun `the weight step is set, cleared back to the app's step and refused at zero`() =
        runTest {
            val viewModel = edit(bench)
            assertEquals(1.25, viewModel.uiState.value.weightIncrement!!, 0.0)
            assertEquals(2.5, viewModel.uiState.value.appIncrement, 0.0)

            viewModel.onIncrementChange(5.0)
            assertEquals(5.0, viewModel.uiState.value.weightIncrement!!, 0.0)
            assertNull(viewModel.uiState.value.incrementError)

            viewModel.onIncrementChange(0.0)
            assertEquals(IncrementError.NOT_ABOVE_ZERO, viewModel.uiState.value.incrementError)
            assertFalse(viewModel.uiState.value.canSave)

            viewModel.onIncrementChange(null)
            assertNull(viewModel.uiState.value.incrementError)
            viewModel.save()
            assertNull(exercises.getExercise(bench.id)!!.weightIncrementKg)
        }

    @Test
    fun `the rest time is set, cleared back to the app's default and refused above 30 minutes`() =
        runTest {
            val viewModel = edit(bench)
            assertEquals(120L, viewModel.uiState.value.restSeconds)
            assertEquals(150L, viewModel.uiState.value.appRestSeconds)

            viewModel.onRestChange(REST_TOO_LONG)
            assertEquals(RestTimeError.TOO_LONG, viewModel.uiState.value.restError)
            assertFalse(viewModel.uiState.value.canSave)

            viewModel.onRestChange(0)
            assertNull(viewModel.uiState.value.restError)
            viewModel.save()
            assertNull(exercises.getExercise(bench.id)!!.restSeconds)
        }

    @Test
    fun `the graph that opens first and the weight unit are set and cleared`() =
        runTest {
            val viewModel = edit(bench)
            assertEquals(GraphMetric.ESTIMATED_ONE_REP_MAX, viewModel.uiState.value.defaultGraph)
            viewModel.onDefaultGraphChange(null)
            assertNull(viewModel.uiState.value.defaultGraph)
            viewModel.onDefaultGraphChange(GraphMetric.MAX_WEIGHT)
            viewModel.onWeightUnitChange(ExerciseWeightUnit.KILOGRAMS)
            viewModel.save()
            val stored = exercises.getExercise(bench.id)!!
            assertEquals(GraphMetric.MAX_WEIGHT, stored.defaultGraph)
            assertEquals(ExerciseWeightUnit.KILOGRAMS, stored.weightUnit)
        }

    @Test
    fun `More options is closed, remembered, and open while a field inside has an error`() =
        runTest {
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState = savedState)
            assertFalse(viewModel.uiState.value.moreOptionsOpen)

            viewModel.onMoreOptionsChange(true)
            assertTrue(viewModel.uiState.value.moreOptionsOpen)
            assertTrue(viewModel(savedState = savedState).uiState.value.moreOptionsOpen)

            viewModel.onMoreOptionsChange(false)
            assertFalse(viewModel.uiState.value.moreOptionsOpen)
            viewModel.onLinkChange("javascript:alert(1)")
            assertEquals(LinkError.NOT_WEB, viewModel.uiState.value.linkError)
            assertTrue(viewModel.uiState.value.moreOptionsOpen)
            viewModel.onLinkChange("")
            assertFalse(viewModel.uiState.value.moreOptionsOpen)

            viewModel.onRestChange(REST_TOO_LONG)
            assertTrue(viewModel.uiState.value.moreOptionsOpen)
        }

    @Test
    fun `save and new keeps the toggles and starts a new exercise with the defaults`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("Walking Lunge")
            viewModel.onMeasureToggle(SetField.DISTANCE)
            viewModel.saveAndNew()

            val state = viewModel.uiState.value
            assertEquals("", state.name)
            assertEquals(ExerciseType.REPS_AND_DISTANCE, state.type)
            assertEquals("Walking Lunge", state.lastSaved)
            assertFalse(state.isFinished)
            assertEquals(ExerciseType.REPS_AND_DISTANCE, exercises.getExercise(3)!!.type)
        }

    private companion object {
        const val REST_TOO_LONG = 31 * 60L
    }
}
