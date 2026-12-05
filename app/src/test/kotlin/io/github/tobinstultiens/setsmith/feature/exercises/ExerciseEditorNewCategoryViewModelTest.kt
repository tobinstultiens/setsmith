package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** GAP-05: creating a category from the exercise editor's category choice. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseEditorNewCategoryViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = CategoryRules.palette[0], position = 0)
    private val legs = Category(id = 2, name = "Legs", color = CategoryRules.palette[1], position = 1)
    private val categories = FakeCategoryRepository(listOf(chest, legs))
    private val settings = FakeSettingsRepository(initialCategoryOrder = CategoryOrder.MANUAL)
    private val exercises = FakeExerciseRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): ExerciseEditorViewModel {
        val viewModel =
            ExerciseEditorViewModel(
                key = ExerciseEditorKey(),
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

    private suspend fun stored() = categories.observeCategories().first()

    @Test
    fun `New category opens the dialog empty with the colour the category editor suggests`() =
        runTest {
            val viewModel = viewModel()
            assertNull(viewModel.uiState.value.newCategory)

            viewModel.onNewCategory()

            val dialog = viewModel.uiState.value.newCategory
            assertNotNull(dialog)
            assertEquals("", dialog?.name)
            assertEquals(CategoryRules.palette[2], dialog?.color)
            assertEquals(CategoryRules.palette, dialog?.colors)
            assertFalse(dialog!!.canCreate)
            assertNull(dialog.nameError)
        }

    @Test
    fun `Create stores the trimmed name last in the order, selects it and closes the dialog`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("Bench")
            viewModel.onNewCategory()
            viewModel.onNewCategoryNameChange("  Core  ")
            viewModel.onNewCategoryColorChange(CategoryRules.palette[5])
            assertTrue(
                viewModel.uiState.value.newCategory!!
                    .canCreate,
            )

            viewModel.onNewCategoryCreate()

            val core = stored().single { it.name == "Core" }
            assertEquals(CategoryRules.palette[5], core.color)
            assertEquals(2, core.position)
            val state = viewModel.uiState.value
            assertNull(state.newCategory)
            assertEquals(core.id, state.categoryId)
            assertEquals(listOf("Chest", "Legs", "Core"), state.categories.map { it.name })
            assertEquals("Bench", state.name)
        }

    @Test
    fun `a name that exists in other capitals is refused with the taken error and nothing is stored`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNewCategory()
            viewModel.onNewCategoryNameChange("cHeSt")

            val dialog = viewModel.uiState.value.newCategory!!
            assertEquals(CategoryNameError.TAKEN, dialog.nameError)
            assertFalse(dialog.canCreate)

            viewModel.onNewCategoryCreate()

            assertEquals(2, stored().size)
            assertNotNull(viewModel.uiState.value.newCategory)
        }

    @Test
    fun `an empty name shows its error once edited and cannot be created`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNewCategory()
            viewModel.onNewCategoryNameChange("  ")

            val dialog = viewModel.uiState.value.newCategory!!
            assertEquals(CategoryNameError.EMPTY, dialog.nameError)
            assertFalse(dialog.canCreate)
            viewModel.onNewCategoryCreate()
            assertEquals(2, stored().size)
        }

    @Test
    fun `Cancel creates nothing, keeps the previous choice and everything typed`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("Bench")
            viewModel.onNotesChange("Pause")
            viewModel.onTypeChange(ExerciseType.REPS)
            viewModel.onCategoryChange(chest.id)

            viewModel.onNewCategory()
            viewModel.onNewCategoryNameChange("Core")
            viewModel.onNewCategoryDismiss()

            val state = viewModel.uiState.value
            assertNull(state.newCategory)
            assertEquals(2, stored().size)
            assertEquals(chest.id, state.categoryId)
            assertEquals("Bench", state.name)
            assertEquals("Pause", state.notes)
            assertEquals(ExerciseType.REPS, state.type)

            // Opening again starts empty.
            viewModel.onNewCategory()
            assertEquals(
                "",
                viewModel.uiState.value.newCategory
                    ?.name,
            )
        }

    @Test
    fun `the dialog and the form survive the app being restored while it is open`() =
        runTest {
            val savedState = SavedStateHandle()
            viewModel(savedState).apply {
                onNameChange("Bench")
                onNewCategory()
                onNewCategoryNameChange("Core")
                onNewCategoryColorChange(CategoryRules.palette[7])
            }

            val restored = viewModel(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))

            val state = restored.uiState.value
            assertEquals("Bench", state.name)
            assertEquals(NewCategoryUi("Core", CategoryRules.palette[7], canCreate = true), state.newCategory)
        }

    @Test
    fun `a category created and then the editor left unsaved stays stored`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNewCategory()
            viewModel.onNewCategoryNameChange("Core")
            viewModel.onNewCategoryCreate()

            assertEquals(listOf("Chest", "Core", "Legs"), stored().map { it.name })
            assertFalse(viewModel.uiState.value.isFinished)
        }
}
