package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SetCategoryOrderUseCase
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

@OptIn(ExperimentalCoroutinesApi::class)
class ExercisePickerViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF1976D2.toInt())
    private val back = Category(id = 3, name = "Back", color = 0xFF388E3C.toInt())

    private val categories = FakeCategoryRepository(listOf(legs, chest, back))
    private val settings = FakeSettingsRepository()
    private val exercises =
        FakeExerciseRepository(
            listOf(
                exercise(1, "Barbell Bench Press", chest),
                exercise(2, "Dumbbell Fly", chest),
                exercise(3, "cable crossover", chest),
                exercise(4, "Barbell Squat", legs),
                exercise(5, "Leg Press", legs),
            ),
        )

    private fun exercise(
        id: Long,
        name: String,
        category: Category,
    ) = Exercise(id = id, name = name, categoryId = category.id, type = ExerciseType.WEIGHT_AND_REPS)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): ExercisePickerViewModel {
        val viewModel =
            ExercisePickerViewModel(
                savedState,
                ObserveCategoriesInOrderUseCase(categories, settings),
                exercises,
                settings,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `opens on the category list ordered by name`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals(PickerMode.CATEGORIES, state.mode)
            assertEquals(listOf("Back", "Chest", "Legs"), state.categories.map { it.name })
            assertEquals(chest.color, state.categories[1].color)
        }

    @Test
    fun `choosing a category lists its exercises alphabetically, ignoring case`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onCategoryClick(chest.id)

            val state = viewModel.uiState.value
            assertEquals(PickerMode.CATEGORY_EXERCISES, state.mode)
            assertEquals("Chest", state.category?.name)
            assertEquals(
                listOf("Barbell Bench Press", "cable crossover", "Dumbbell Fly"),
                state.exercises.map { it.name },
            )
        }

    @Test
    fun `a category without exercises gives an empty list, not a loading state`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onCategoryClick(back.id)

            val state = viewModel.uiState.value
            assertEquals(PickerMode.CATEGORY_EXERCISES, state.mode)
            assertFalse(state.isLoading)
            assertEquals(emptyList<PickerExerciseUi>(), state.exercises)
        }

    @Test
    fun `searching finds exercises across categories with their category`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onQueryChange("PRE bar")

            val state = viewModel.uiState.value
            assertEquals(PickerMode.SEARCH_RESULTS, state.mode)
            assertEquals("PRE bar", state.query)
            assertEquals(listOf("Barbell Bench Press"), state.exercises.map { it.name })
            assertEquals("Chest", state.exercises.single().categoryName)
            assertEquals(chest.color, state.exercises.single().categoryColor)

            viewModel.onQueryChange("press")
            assertEquals(
                listOf("Barbell Bench Press", "Leg Press"),
                viewModel.uiState.value.exercises
                    .map { it.name },
            )
            assertEquals(
                listOf("Chest", "Legs"),
                viewModel.uiState.value.exercises
                    .map { it.categoryName },
            )
        }

    @Test
    fun `a search without a match gives an empty result, and a blank query returns to the categories`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onQueryChange("zzz")
            assertEquals(PickerMode.SEARCH_RESULTS, viewModel.uiState.value.mode)
            assertEquals(emptyList<PickerExerciseUi>(), viewModel.uiState.value.exercises)

            viewModel.onQueryChange("   ")
            assertEquals(PickerMode.CATEGORIES, viewModel.uiState.value.mode)
        }

    @Test
    fun `stepping back leaves a category or a search for the category list`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onCategoryClick(legs.id)
            viewModel.onStepBack()
            assertEquals(PickerMode.CATEGORIES, viewModel.uiState.value.mode)
            assertNull(viewModel.uiState.value.category)

            viewModel.onQueryChange("squat")
            viewModel.onStepBack()
            assertEquals(PickerMode.CATEGORIES, viewModel.uiState.value.mode)
            assertEquals("", viewModel.uiState.value.query)
        }

    @Test
    fun `lists update when the repositories change`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onCategoryClick(legs.id)

            exercises.addExercise(exercise(0, "Lunge", legs))
            assertEquals(
                listOf("Barbell Squat", "Leg Press", "Lunge"),
                viewModel.uiState.value.exercises
                    .map { it.name },
            )

            viewModel.onStepBack()
            categories.addCategory(Category(name = "Arms", color = 0xFF000000.toInt()))
            assertEquals(
                listOf("Arms", "Back", "Chest", "Legs"),
                viewModel.uiState.value.categories
                    .map { it.name },
            )

            viewModel.onQueryChange("lunge")
            exercises.addExercise(exercise(0, "Walking Lunge", legs))
            assertEquals(
                listOf("Lunge", "Walking Lunge"),
                viewModel.uiState.value.exercises
                    .map { it.name },
            )
        }

    @Test
    fun `the open category and the query survive a restored saved state`() =
        runTest {
            val saved = SavedStateHandle()
            viewModel(saved).onCategoryClick(chest.id)

            val restored = viewModel(saved).uiState.value
            assertEquals(PickerMode.CATEGORY_EXERCISES, restored.mode)
            assertEquals("Chest", restored.category?.name)

            saved["query"] = "squat"
            assertEquals(
                listOf("Barbell Squat"),
                viewModel(saved)
                    .uiState.value.exercises
                    .map { it.name },
            )
        }

    @Test
    fun `a category that was deleted while open falls back to the category list`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onCategoryClick(back.id)

            categories.deleteCategory(back.id, categories.getCategoryContents(back.id)!!)

            assertEquals(PickerMode.CATEGORIES, viewModel.uiState.value.mode)
        }

    @Test
    fun `the open category's title follows a rename and a recolour`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onCategoryClick(chest.id)
            assertEquals(PickerCategoryUi(chest.id, "Chest", chest.color, count = 3), viewModel.uiState.value.category)

            categories.updateCategory(chest.copy(name = "Pecs", color = CategoryRules.palette[4]))

            assertEquals(
                PickerCategoryUi(chest.id, "Pecs", CategoryRules.palette[4], count = 3),
                viewModel.uiState.value.category,
            )
        }

    @Test
    fun `the category list follows the chosen order and a reorder`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(
                listOf("Back", "Chest", "Legs"),
                viewModel.uiState.value.categories
                    .map { it.name },
            )

            // Manual order starts from the order shown, then follows the positions.
            SetCategoryOrderUseCase(categories, settings)(CategoryOrder.MANUAL)
            categories.reorderCategories(listOf(legs.id, back.id, chest.id))
            assertEquals(
                listOf("Legs", "Back", "Chest"),
                viewModel.uiState.value.categories
                    .map { it.name },
            )

            settings.setCategoryOrder(CategoryOrder.ALPHABETICAL)
            assertEquals(
                listOf("Back", "Chest", "Legs"),
                viewModel.uiState.value.categories
                    .map { it.name },
            )
        }

    @Test
    fun `limited to a type and without one exercise, search and categories list only what may be picked`() =
        runTest {
            exercises.addExercise(
                Exercise(id = 6, name = "Sled Push", categoryId = legs.id, type = ExerciseType.WEIGHT_AND_DISTANCE),
            )
            val viewModel =
                ExercisePickerViewModel(
                    SavedStateHandle(),
                    ObserveCategoriesInOrderUseCase(categories, settings),
                    exercises,
                    settings,
                    ExerciseFilter(type = ExerciseType.WEIGHT_AND_REPS, excludedId = 4),
                )
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
            assertTrue(viewModel.uiState.value.isLimitedToType)

            viewModel.onCategoryClick(legs.id)
            assertEquals(
                listOf("Leg Press"),
                viewModel.uiState.value.exercises
                    .map { it.name },
            )

            viewModel.onStepBack()
            viewModel.onQueryChange("s")
            assertEquals(
                listOf("Barbell Bench Press", "cable crossover", "Leg Press"),
                viewModel.uiState.value.exercises
                    .map { it.name },
            )
        }

    @Test
    fun `by default the picker is not limited`() =
        runTest {
            assertFalse(viewModel().uiState.value.isLimitedToType)
        }
}
