package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryDeletion
import kotlinx.coroutines.flow.Flow

/**
 * Stored categories. All functions are main-safe.
 *
 * Names are unique ignoring case ([CategoryRules.isNameTaken]): [addCategory] and [updateCategory] check the name
 * against the stored ones and write in one transaction, so two writes at the same time cannot both store a name.
 */
interface CategoryRepository {
    /** All categories ordered by name, ignoring case; emits again whenever they change. */
    fun observeCategories(): Flow<List<Category>>

    /** The category with [id], or null if there is none. */
    suspend fun getCategory(id: Long): Category?

    /**
     * Stores a new category after all others in the manual order, ignoring [Category.id] and [Category.position],
     * and returns its new id.
     *
     * @throws CategoryNameTakenException if another category has the same name, ignoring case; nothing is stored.
     */
    suspend fun addCategory(category: Category): Long

    /**
     * Changes the name and colour of the stored category with the same id; its position stays.
     *
     * @throws CategoryNameTakenException if another category has the same name, ignoring case; nothing is changed.
     */
    suspend fun updateCategory(category: Category)

    /**
     * Gives the categories in [ids] the manual positions 0, 1, 2, ... in list order, in one transaction.
     * Categories not in [ids] keep their positions.
     */
    suspend fun reorderCategories(ids: List<Long>)

    /** How many exercises and logged sets deleting the category [id] would remove; null if there is no such category. */
    suspend fun getCategoryContents(id: Long): CategoryContents?

    /**
     * Deletes the category [id] with its exercises and their logged sets, but only if it still holds exactly
     * [confirmed] (what the user was shown). Counting and deleting happen in one transaction, so what is removed
     * is what was counted.
     */
    suspend fun deleteCategory(
        id: Long,
        confirmed: CategoryContents,
    ): CategoryDeletion

    /** Deletes the category, its exercises and their logged sets without checking what it holds. */
    suspend fun deleteCategory(id: Long)
}

/** Thrown when a category would get a name that another category already has, ignoring case. */
class CategoryNameTakenException(
    name: String,
) : IllegalArgumentException("A category named \"$name\" already exists")
