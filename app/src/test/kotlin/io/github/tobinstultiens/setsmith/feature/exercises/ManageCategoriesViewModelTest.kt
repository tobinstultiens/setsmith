package io.github.tobinstultiens.setsmith.feature.exercises

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SetCategoryOrderUseCase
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ManageCategoriesViewModelTest {
    private val legs = Category(id = 1, name = "Legs", color = 0xFF6D4C41.toInt(), position = 0)
    private val abs = Category(id = 2, name = "abs", color = 0xFFF9A825.toInt(), position = 1)
    private val chest = Category(id = 3, name = "Chest", color = 0xFFE53935.toInt(), position = 2)

    private val categories = FakeCategoryRepository(listOf(legs, abs, chest))
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): ManageCategoriesViewModel {
        val viewModel =
            ManageCategoriesViewModel(
                ObserveCategoriesInOrderUseCase(categories, settings),
                categories,
                SetCategoryOrderUseCase(categories, settings),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun ManageCategoriesViewModel.names() = uiState.value.categories.map { it.name }

    @Test
    fun `lists every category with its colour, alphabetically by default`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals(CategoryOrder.ALPHABETICAL, state.order)
            assertFalse(state.canReorder)
            assertEquals(
                listOf(
                    ManagedCategoryRow(2, "abs", abs.color),
                    ManagedCategoryRow(3, "Chest", chest.color),
                    ManagedCategoryRow(1, "Legs", legs.color),
                ),
                state.categories,
            )
        }

    @Test
    fun `switching to custom order keeps the order shown and stores the choice`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onOrderChange(CategoryOrder.MANUAL)

            assertTrue(viewModel.uiState.value.canReorder)
            assertEquals(listOf("abs", "Chest", "Legs"), viewModel.names())
            assertEquals(CategoryOrder.MANUAL, settings.categoryOrder.first())
            assertEquals(listOf(listOf(2L, 3L, 1L)), categories.reorders)
        }

    @Test
    fun `a drop stores the new order in one write and the list follows`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onOrderChange(CategoryOrder.MANUAL)

            viewModel.onReorder(listOf(1, 2, 3))
            viewModel.onReorder(listOf(1, 2, 3))

            assertEquals(listOf("Legs", "abs", "Chest"), viewModel.names())
            assertEquals("one write for the switch, one for the drop", 2, categories.reorders.size)
            assertEquals(listOf(1L, 2L, 3L), categories.reorders.last())
        }

    @Test
    fun `nothing is reordered while the order is alphabetical`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onReorder(listOf(1, 2, 3))
            viewModel.onMove(1, -1)

            assertTrue(categories.reorders.isEmpty())
            assertEquals(listOf("abs", "Chest", "Legs"), viewModel.names())
        }

    @Test
    fun `move up and down shift one place and stop at the ends`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onOrderChange(CategoryOrder.MANUAL)

            viewModel.onMove(1, -1)
            assertEquals(listOf("abs", "Legs", "Chest"), viewModel.names())

            viewModel.onMove(2, -1)
            viewModel.onMove(3, 1)
            assertEquals(listOf("abs", "Legs", "Chest"), viewModel.names())
            assertEquals("the switch and one move", 2, categories.reorders.size)
        }

    @Test
    fun `switching back to alphabetical lists by name again`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onOrderChange(CategoryOrder.MANUAL)
            viewModel.onReorder(listOf(1, 3, 2))

            viewModel.onOrderChange(CategoryOrder.ALPHABETICAL)

            assertEquals(CategoryOrder.ALPHABETICAL, viewModel.uiState.value.order)
            assertEquals(listOf("abs", "Chest", "Legs"), viewModel.names())
        }
}
