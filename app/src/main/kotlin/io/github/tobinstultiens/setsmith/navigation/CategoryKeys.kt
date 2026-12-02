package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/*
 * Keys of category management (EXR-01), opened from the exercise picker's category list.
 */

/** All categories: their order, and adding, changing and deleting them. */
@Serializable
data object ManageCategoriesKey : NavKey

/** Creates a category, or changes the category [categoryId] when it is not [NEW_CATEGORY]. */
@Serializable
data class CategoryEditorKey(
    val categoryId: Long = NEW_CATEGORY,
) : NavKey {
    companion object {
        const val NEW_CATEGORY = 0L
    }
}
