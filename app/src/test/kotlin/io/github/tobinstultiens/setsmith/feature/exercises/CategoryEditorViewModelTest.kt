package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.navigation.CategoryEditorKey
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

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryEditorViewModelTest {
    private val palette = CategoryRules.palette
    private val offPalette = 0xFF000000.toInt()
    private val chest = Category(id = 1, name = "Chest", color = palette[0], position = 0)
    private val legs = Category(id = 2, name = "Legs", color = offPalette, position = 1)

    private val categories = FakeCategoryRepository(listOf(chest, legs))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        categoryId: Long = CategoryEditorKey.NEW_CATEGORY,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): CategoryEditorViewModel {
        val viewModel =
            CategoryEditorViewModel(
                CategoryEditorKey(categoryId),
                categories,
                SaveCategoryUseCase(categories),
                savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `a new category starts empty with the first unused palette colour and no error yet`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertTrue(state.isNew)
            assertEquals("", state.name)
            assertEquals(palette[1], state.color)
            assertEquals(palette, state.colors)
            assertNull(state.nameError)
            assertFalse(state.canSave)
        }

    @Test
    fun `saving a new category stores it trimmed with the chosen colour and finishes`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onNameChange("  Mobility ")
            viewModel.onColorChange(palette[4])
            assertTrue(viewModel.uiState.value.canSave)
            viewModel.save()

            assertTrue(viewModel.uiState.value.isFinished)
            val stored = categories.observeCategories().first().single { it.name == "Mobility" }
            assertEquals(palette[4], stored.color)
            assertEquals(2, stored.position)
        }

    @Test
    fun `a taken name is shown at once, an empty one after editing, and neither can be saved`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onNameChange("chest")
            assertEquals(CategoryNameError.TAKEN, viewModel.uiState.value.nameError)
            assertFalse(viewModel.uiState.value.canSave)
            viewModel.save()
            assertFalse(viewModel.uiState.value.isFinished)

            viewModel.onNameChange("   ")
            assertEquals(CategoryNameError.EMPTY, viewModel.uiState.value.nameError)
            assertFalse(viewModel.uiState.value.canSave)
            assertEquals(2, categories.observeCategories().first().size)
        }

    @Test
    fun `an existing category can be renamed to other capitals and recoloured`() =
        runTest {
            val viewModel = viewModel(chest.id)
            assertEquals("Chest", viewModel.uiState.value.name)
            assertEquals(chest.color, viewModel.uiState.value.color)

            viewModel.onNameChange("CHEST")
            assertNull(viewModel.uiState.value.nameError)
            viewModel.onColorChange(palette[5])
            viewModel.save()

            assertTrue(viewModel.uiState.value.isFinished)
            assertEquals(chest.copy(name = "CHEST", color = palette[5]), categories.getCategory(chest.id))
        }

    @Test
    fun `a colour from before the palette is offered first and kept unless another is picked`() =
        runTest {
            val viewModel = viewModel(legs.id)

            assertEquals(listOf(offPalette) + palette, viewModel.uiState.value.colors)
            viewModel.onNameChange("Lower Body")
            viewModel.save()

            assertEquals(legs.copy(name = "Lower Body"), categories.getCategory(legs.id))
        }

    @Test
    fun `the draft survives a restored saved state`() =
        runTest {
            val saved = SavedStateHandle()
            viewModel(chest.id, saved).onNameChange("Pecs")

            val restored = viewModel(chest.id, saved).uiState.value

            assertEquals("Pecs", restored.name)
            assertEquals("Chest", restored.storedName)
        }

    @Test
    fun `delete shows what goes with the category and removes it once confirmed`() =
        runTest {
            categories.setContents(chest.id, CategoryContents(exerciseCount = 5, setCount = 12))
            val viewModel = viewModel(chest.id)

            viewModel.requestDelete()
            assertEquals(
                PendingDeletion(CategoryContents(5, 12), countsChanged = false),
                viewModel.uiState.value.deletion,
            )
            viewModel.confirmDelete()

            assertTrue(viewModel.uiState.value.isFinished)
            assertNull(categories.getCategory(chest.id))
        }

    @Test
    fun `cancelling the confirmation deletes nothing`() =
        runTest {
            val viewModel = viewModel(chest.id)

            viewModel.requestDelete()
            viewModel.dismissDelete()

            assertNull(viewModel.uiState.value.deletion)
            assertFalse(viewModel.uiState.value.isFinished)
            assertEquals(chest, categories.getCategory(chest.id))
        }

    @Test
    fun `when the numbers changed after they were shown nothing is deleted and the new ones are shown`() =
        runTest {
            categories.setContents(chest.id, CategoryContents(5, 12))
            val viewModel = viewModel(chest.id)
            viewModel.requestDelete()

            categories.setContents(chest.id, CategoryContents(5, 13))
            viewModel.confirmDelete()

            assertEquals(
                PendingDeletion(CategoryContents(5, 13), countsChanged = true),
                viewModel.uiState.value.deletion,
            )
            assertEquals(chest, categories.getCategory(chest.id))

            viewModel.confirmDelete()
            assertTrue(viewModel.uiState.value.isFinished)
            assertNull(categories.getCategory(chest.id))
        }

    @Test
    fun `delete counts the goals of the exercises and a goal added meanwhile is shown again`() =
        runTest {
            categories.setContents(chest.id, CategoryContents(exerciseCount = 2, setCount = 4, goalCount = 3))
            val viewModel = viewModel(chest.id)
            viewModel.requestDelete()
            assertEquals(
                PendingDeletion(CategoryContents(2, 4, 3), countsChanged = false),
                viewModel.uiState.value.deletion,
            )

            categories.setContents(chest.id, CategoryContents(2, 4, 4))
            viewModel.confirmDelete()
            assertEquals(
                PendingDeletion(CategoryContents(2, 4, 4), countsChanged = true),
                viewModel.uiState.value.deletion,
            )
            assertEquals(chest, categories.getCategory(chest.id))

            viewModel.confirmDelete()
            assertTrue(viewModel.uiState.value.isFinished)
            assertNull(categories.getCategory(chest.id))
        }

    @Test
    fun `an open confirmation survives a restored saved state`() =
        runTest {
            categories.setContents(chest.id, CategoryContents(2, 3, 5))
            val saved = SavedStateHandle()
            viewModel(chest.id, saved).requestDelete()

            assertEquals(
                CategoryContents(2, 3, 5),
                viewModel(chest.id, saved)
                    .uiState.value.deletion
                    ?.contents,
            )
        }

    @Test
    fun `editing a category that no longer exists closes the editor`() =
        runTest {
            categories.deleteCategory(legs.id, categories.getCategoryContents(legs.id)!!)

            assertTrue(viewModel(legs.id).uiState.value.isFinished)
        }
}
