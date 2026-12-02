package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase.Companion.NEW_CATEGORY
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryUseCasesTest {
    private val red = CategoryRules.palette[0]
    private val blue = CategoryRules.palette[4]
    private val offPalette = 0xFF000000.toInt()

    private val categories =
        FakeCategoryRepository(
            listOf(
                Category(id = 1, name = "Legs", color = red, position = 0),
                Category(id = 2, name = "abs", color = blue, position = 1),
                Category(id = 3, name = "Chest", color = offPalette, position = 2),
            ),
        )
    private val settings = FakeSettingsRepository()
    private val save = SaveCategoryUseCase(categories)

    private suspend fun names() = categories.observeCategories().first().map { it.name }

    @Test
    fun `a new category is stored trimmed with its colour, after the others in the manual order`() =
        runTest {
            val result = save(NEW_CATEGORY, "  Mobility ", blue)

            val id = (result as SaveCategoryResult.Saved).id
            assertEquals(Category(id = id, name = "Mobility", color = blue, position = 3), categories.getCategory(id))
        }

    @Test
    fun `an empty or taken name is rejected and nothing is stored`() =
        runTest {
            assertEquals(SaveCategoryResult.InvalidName(CategoryNameError.EMPTY), save(NEW_CATEGORY, "  ", red))
            assertEquals(SaveCategoryResult.InvalidName(CategoryNameError.TAKEN), save(NEW_CATEGORY, "LEGS", red))
            assertEquals(SaveCategoryResult.InvalidName(CategoryNameError.TAKEN), save(1, "Abs", red))

            assertEquals(listOf("abs", "Chest", "Legs"), names())
        }

    @Test
    fun `a category can be renamed to its own name with other capitals and recoloured`() =
        runTest {
            assertEquals(SaveCategoryResult.Saved(1), save(1, "LEGS", blue))

            assertEquals(Category(id = 1, name = "LEGS", color = blue, position = 0), categories.getCategory(1))
        }

    @Test
    fun `a colour outside the palette is only kept, never newly chosen`() =
        runTest {
            assertEquals(SaveCategoryResult.InvalidColor, save(NEW_CATEGORY, "Mobility", offPalette))
            assertEquals(SaveCategoryResult.InvalidColor, save(1, "Legs", offPalette))
            assertEquals(SaveCategoryResult.Saved(3), save(3, "Pecs", offPalette))

            assertEquals(offPalette, categories.getCategory(3)?.color)
            assertEquals(red, categories.getCategory(1)?.color)
        }

    @Test
    fun `changing a category that was deleted meanwhile stores nothing`() =
        runTest {
            categories.deleteCategory(2, categories.getCategoryContents(2)!!)

            assertEquals(SaveCategoryResult.NotFound, save(2, "Core", red))
            assertEquals(listOf("Chest", "Legs"), names())
        }

    @Test
    fun `a name taken between the check and the write is reported as taken`() =
        runTest {
            // The repository checks again in its write transaction; this stands in for a name stored meanwhile.
            val racing =
                object : CategoryRepository by categories {
                    override suspend fun addCategory(category: Category): Long =
                        throw CategoryNameTakenException(category.name)
                }

            assertEquals(
                SaveCategoryResult.InvalidName(CategoryNameError.TAKEN),
                SaveCategoryUseCase(racing)(NEW_CATEGORY, "Mobility", red),
            )
        }

    @Test
    fun `categories are observed in the stored order and follow a change of it`() =
        runTest {
            val observe = ObserveCategoriesInOrderUseCase(categories, settings)

            val alphabetical = observe().first()
            assertEquals(CategoryOrder.ALPHABETICAL, alphabetical.order)
            assertEquals(listOf("abs", "Chest", "Legs"), alphabetical.categories.map { it.name })

            settings.setCategoryOrder(CategoryOrder.MANUAL)
            assertEquals(listOf("Legs", "abs", "Chest"), observe().first().categories.map { it.name })
        }

    @Test
    fun `switching to manual order starts from the alphabetical order shown until then, in one write`() =
        runTest {
            val setOrder = SetCategoryOrderUseCase(categories, settings)

            setOrder(CategoryOrder.MANUAL)

            assertEquals(CategoryOrder.MANUAL, settings.categoryOrder.first())
            assertEquals(listOf(listOf(2L, 3L, 1L)), categories.reorders)
            assertEquals(
                listOf("abs", "Chest", "Legs"),
                ObserveCategoriesInOrderUseCase(categories, settings)().first().categories.map { it.name },
            )
        }

    @Test
    fun `choosing the order that is already stored writes nothing, and alphabetical keeps the positions`() =
        runTest {
            val setOrder = SetCategoryOrderUseCase(categories, settings)

            setOrder(CategoryOrder.ALPHABETICAL)
            assertTrue(categories.reorders.isEmpty())

            setOrder(CategoryOrder.MANUAL)
            categories.reorderCategories(listOf(1, 3, 2))
            setOrder(CategoryOrder.MANUAL)
            setOrder(CategoryOrder.ALPHABETICAL)

            assertEquals(CategoryOrder.ALPHABETICAL, settings.categoryOrder.first())
            assertEquals(2, categories.reorders.size)
            assertEquals(listOf(0, 2, 1), listOf(1L, 2L, 3L).map { categories.getCategory(it)?.position })
        }

    @Test
    fun `the fake deletes only what was confirmed, like the real repository`() =
        runTest {
            categories.setContents(1, CategoryContents(exerciseCount = 2, setCount = 5))

            assertEquals(
                CategoryDeletion.Changed(CategoryContents(2, 5)),
                categories.deleteCategory(1, CategoryContents(2, 4)),
            )
            assertEquals(listOf("abs", "Chest", "Legs"), names())
            assertEquals(
                CategoryDeletion.Deleted(CategoryContents(2, 5)),
                categories.deleteCategory(1, CategoryContents(2, 5)),
            )
            assertEquals(CategoryDeletion.NotFound, categories.deleteCategory(1, CategoryContents(2, 5)))
            assertEquals(listOf("abs", "Chest"), names())
        }
}
