package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The equipment choice of the exercise editor (EQP-02): the draft, what is saved and what survives rotation. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseEditorEquipmentViewModelTest {
    private val legs = Category(id = 1, name = "Legs", color = 0, position = 0)
    private val farmersWalk =
        Exercise(
            id = 1,
            name = "Farmer's Walk",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            equipment = setOf(Equipment.DUMBBELL, Equipment.KETTLEBELL),
        )

    private val categories = FakeCategoryRepository(listOf(legs))
    private val settings =
        FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC, initialCategoryOrder = CategoryOrder.MANUAL)
    private val exercises = FakeExerciseRepository(initial = listOf(farmersWalk))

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
                saveExercise =
                    SaveExerciseUseCase(exercises, categories, settings, FakeGoalRepository(exercises)),
                saveCategory = SaveCategoryUseCase(categories),
                savedState = savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `a new exercise starts with no equipment, whatever its name says`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("Dumbbell Curl")

            assertEquals(emptySet<Equipment>(), viewModel.uiState.value.equipment)
        }

    @Test
    fun `an existing exercise shows the equipment that is stored`() =
        runTest {
            val state = viewModel(ExerciseEditorKey(exerciseId = farmersWalk.id)).uiState.value

            assertEquals(setOf(Equipment.DUMBBELL, Equipment.KETTLEBELL), state.equipment)
        }

    @Test
    fun `toggling chooses and clears a kind`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEquipmentToggle(Equipment.CABLE)
            viewModel.onEquipmentToggle(Equipment.BARBELL)
            assertEquals(setOf(Equipment.BARBELL, Equipment.CABLE), viewModel.uiState.value.equipment)

            viewModel.onEquipmentToggle(Equipment.CABLE)
            viewModel.onEquipmentToggle(Equipment.BARBELL)
            assertEquals(emptySet<Equipment>(), viewModel.uiState.value.equipment)
        }

    @Test
    fun `saving a new exercise stores the chosen set`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("Goblet Squat")
            viewModel.onEquipmentToggle(Equipment.KETTLEBELL)
            viewModel.onEquipmentToggle(Equipment.DUMBBELL)
            viewModel.save()

            assertTrue(viewModel.uiState.value.isFinished)
            assertEquals(setOf(Equipment.DUMBBELL, Equipment.KETTLEBELL), exercises.getExercise(2)?.equipment)
        }

    @Test
    fun `saving a new exercise with none chosen stores none`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("Goblet Squat")
            viewModel.save()

            assertEquals(emptySet<Equipment>(), exercises.getExercise(2)?.equipment)
        }

    @Test
    fun `saving a change replaces the stored set, also with none`() =
        runTest {
            val viewModel = viewModel(ExerciseEditorKey(exerciseId = farmersWalk.id))
            viewModel.onEquipmentToggle(Equipment.KETTLEBELL)
            viewModel.onEquipmentToggle(Equipment.MACHINE)
            viewModel.save()
            assertEquals(setOf(Equipment.DUMBBELL, Equipment.MACHINE), exercises.getExercise(1)?.equipment)

            val second = viewModel(ExerciseEditorKey(exerciseId = farmersWalk.id))
            second.onEquipmentToggle(Equipment.DUMBBELL)
            second.onEquipmentToggle(Equipment.MACHINE)
            second.save()
            assertEquals(emptySet<Equipment>(), exercises.getExercise(1)?.equipment)
        }

    @Test
    fun `a changed choice is part of the draft and survives a rotation`() =
        runTest {
            val savedState = SavedStateHandle()
            val before = viewModel(ExerciseEditorKey(exerciseId = farmersWalk.id), savedState)
            before.onEquipmentToggle(Equipment.CABLE)

            val after = viewModel(ExerciseEditorKey(exerciseId = farmersWalk.id), savedState)

            assertEquals(
                setOf(Equipment.DUMBBELL, Equipment.CABLE, Equipment.KETTLEBELL),
                after.uiState.value.equipment,
            )
        }

    @Test
    fun `save and new starts the next exercise with none chosen`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("Goblet Squat")
            viewModel.onEquipmentToggle(Equipment.KETTLEBELL)
            viewModel.saveAndNew()

            assertEquals(emptySet<Equipment>(), viewModel.uiState.value.equipment)
            assertEquals(setOf(Equipment.KETTLEBELL), exercises.getExercise(2)?.equipment)
        }
}
