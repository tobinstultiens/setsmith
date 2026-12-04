package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * What deleting a category removes along with the category itself: all of its exercises, and all logged sets and
 * goals of those exercises. The numbers are counted in one read, so they describe the same moment.
 */
data class CategoryContents(
    val exerciseCount: Int,
    val setCount: Int,
    val goalCount: Int = 0,
)

/** The outcome of deleting a category whose contents the user confirmed. */
sealed interface CategoryDeletion {
    /** The category, its exercises and their sets were deleted; exactly [removed] was removed. */
    data class Deleted(
        val removed: CategoryContents,
    ) : CategoryDeletion

    /**
     * Nothing was deleted because the category no longer holds what the user confirmed; [current] is what it
     * holds now and has to be confirmed instead.
     */
    data class Changed(
        val current: CategoryContents,
    ) : CategoryDeletion

    /** Nothing was deleted because the category does not exist (any more). */
    data object NotFound : CategoryDeletion
}
