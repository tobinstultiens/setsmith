package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import kotlinx.coroutines.flow.Flow

/** Stored categories. All functions are main-safe. */
interface CategoryRepository {
    /** All categories ordered by name, ignoring case; emits again whenever they change. */
    fun observeCategories(): Flow<List<Category>>

    /** The category with [id], or null if there is none. */
    suspend fun getCategory(id: Long): Category?

    /** Stores a new category, ignoring [Category.id], and returns its new id. */
    suspend fun addCategory(category: Category): Long

    /** Replaces the stored category with the same id. */
    suspend fun updateCategory(category: Category)

    /** Deletes the category, its exercises and their logged sets. */
    suspend fun deleteCategory(id: Long)
}
