package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryDeletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [CategoryRepository] for tests. Keeps the contracts of the real one: the ordering, positions at the
 * end for new categories, and names unique ignoring case.
 *
 * It does not know about exercises: what a category holds is whatever a test sets with [setContents] (nothing
 * until then), and deleting a category does not reach into a [FakeExerciseRepository]; tests that need the
 * cascade delete the exercises themselves.
 */
class FakeCategoryRepository(
    initial: List<Category> = emptyList(),
) : CategoryRepository {
    private val categories = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1
    private val contents = mutableMapOf<Long, CategoryContents>()

    /** The ids of every [reorderCategories] call, in order, so tests can check that an order was written in one go. */
    val reorders = mutableListOf<List<Long>>()

    override fun observeCategories(): Flow<List<Category>> =
        categories.map { all -> all.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }) }

    override suspend fun getCategory(id: Long): Category? = categories.value.firstOrNull { it.id == id }

    override suspend fun addCategory(category: Category): Long {
        checkName(category.name, exceptId = null)
        val id = nextId++
        categories.update { all ->
            all + category.copy(id = id, position = (all.maxOfOrNull { it.position } ?: -1) + 1)
        }
        return id
    }

    override suspend fun updateCategory(category: Category) {
        checkName(category.name, exceptId = category.id)
        categories.update { all ->
            all.map { if (it.id == category.id) it.copy(name = category.name, color = category.color) else it }
        }
    }

    override suspend fun reorderCategories(ids: List<Long>) {
        reorders += ids
        categories.update { all ->
            all.map { category ->
                val index = ids.indexOf(category.id)
                if (index >= 0) category.copy(position = index) else category
            }
        }
    }

    override suspend fun getCategoryContents(id: Long): CategoryContents? =
        if (getCategory(id) == null) null else contents[id] ?: CategoryContents(0, 0)

    override suspend fun deleteCategory(
        id: Long,
        confirmed: CategoryContents,
    ): CategoryDeletion {
        val current = getCategoryContents(id) ?: return CategoryDeletion.NotFound
        if (current != confirmed) return CategoryDeletion.Changed(current)
        deleteCategory(id)
        return CategoryDeletion.Deleted(current)
    }

    override suspend fun deleteCategory(id: Long) {
        contents.remove(id)
        categories.update { all -> all.filterNot { it.id == id } }
    }

    /** Sets what the category [id] holds, as [getCategoryContents] and [deleteCategory] see it. */
    fun setContents(
        id: Long,
        categoryContents: CategoryContents,
    ) {
        contents[id] = categoryContents
    }

    private fun checkName(
        name: String,
        exceptId: Long?,
    ) {
        val others = categories.value.filter { it.id != exceptId }.map { it.name }
        if (CategoryRules.isNameTaken(name, others)) throw CategoryNameTakenException(name)
    }
}
