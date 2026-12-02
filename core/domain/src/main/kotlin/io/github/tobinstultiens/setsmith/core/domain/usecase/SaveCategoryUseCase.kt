package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** The outcome of [SaveCategoryUseCase]. */
sealed interface SaveCategoryResult {
    /** Stored; [id] is the category's id (the new one for a new category). */
    data class Saved(
        val id: Long,
    ) : SaveCategoryResult

    /** Nothing stored: the name is not accepted. */
    data class InvalidName(
        val error: CategoryNameError,
    ) : SaveCategoryResult

    /** Nothing stored: the colour is not one the category may have ([CategoryRules.isAllowedColor]). */
    data object InvalidColor : SaveCategoryResult

    /** Nothing stored: the category being changed no longer exists. */
    data object NotFound : SaveCategoryResult
}

/**
 * Creates a category ([NEW_CATEGORY]) or renames and recolours one, applying [CategoryRules]: the name is
 * trimmed, must not be empty and must not be another category's name ignoring case; the colour comes from the
 * palette. The repository checks the name again in the transaction that writes it, so a name taken at the same
 * moment is reported as [CategoryNameError.TAKEN] rather than stored twice.
 */
class SaveCategoryUseCase
    @Inject
    constructor(
        private val categories: CategoryRepository,
    ) {
        suspend operator fun invoke(
            categoryId: Long,
            name: String,
            color: Int,
        ): SaveCategoryResult {
            val all = categories.observeCategories().first()
            val current = all.firstOrNull { it.id == categoryId }
            val nameError = CategoryRules.nameError(name, categoryId, all)
            return when {
                categoryId != NEW_CATEGORY && current == null -> SaveCategoryResult.NotFound
                nameError != null -> SaveCategoryResult.InvalidName(nameError)
                !CategoryRules.isAllowedColor(color, current?.color) -> SaveCategoryResult.InvalidColor
                else -> store(current, CategoryRules.normalizedName(name), color)
            }
        }

        private suspend fun store(
            current: Category?,
            name: String,
            color: Int,
        ): SaveCategoryResult =
            try {
                if (current == null) {
                    SaveCategoryResult.Saved(categories.addCategory(Category(name = name, color = color)))
                } else {
                    categories.updateCategory(current.copy(name = name, color = color))
                    SaveCategoryResult.Saved(current.id)
                }
            } catch (_: CategoryNameTakenException) {
                SaveCategoryResult.InvalidName(CategoryNameError.TAKEN)
            }

        companion object {
            /** The id passed to create a category instead of changing one. */
            const val NEW_CATEGORY = 0L
        }
    }
