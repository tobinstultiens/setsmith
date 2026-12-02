package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [CategoryRepository] for tests. Keeps the ordering contract of the real one.
 * Deleting a category does not reach into a [FakeExerciseRepository]; tests that need the
 * cascade delete the exercises themselves.
 */
class FakeCategoryRepository(
    initial: List<Category> = emptyList(),
) : CategoryRepository {
    private val categories = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeCategories(): Flow<List<Category>> =
        categories.map { all -> all.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }) }

    override suspend fun getCategory(id: Long): Category? = categories.value.firstOrNull { it.id == id }

    override suspend fun addCategory(category: Category): Long {
        val id = nextId++
        categories.update { it + category.copy(id = id) }
        return id
    }

    override suspend fun updateCategory(category: Category) {
        categories.update { all -> all.map { if (it.id == category.id) category else it } }
    }

    override suspend fun deleteCategory(id: Long) {
        categories.update { all -> all.filterNot { it.id == id } }
    }
}
