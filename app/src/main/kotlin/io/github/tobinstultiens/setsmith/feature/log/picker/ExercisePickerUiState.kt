package io.github.tobinstultiens.setsmith.feature.log.picker

/** What the picker lists. */
enum class PickerMode {
    /** The category list, with the search field above it. */
    CATEGORIES,

    /** The exercises of one category. */
    CATEGORY_EXERCISES,

    /** Exercises of all categories that match the search query, with the search field above them. */
    SEARCH_RESULTS,
}

/**
 * What the exercise picker shows. [categories] is filled in [PickerMode.CATEGORIES]; [category] and [exercises]
 * in [PickerMode.CATEGORY_EXERCISES]; [exercises] alone in [PickerMode.SEARCH_RESULTS]. [query] is the text in
 * the search field. [isLoading] is true until the lists have been read, so empty messages do not flash.
 * [isLimitedToType] is true when only exercises of one type are listed (replacing an exercise in a workout), which
 * the picker says above its list.
 */
data class ExercisePickerUiState(
    val mode: PickerMode = PickerMode.CATEGORIES,
    val query: String = "",
    val isLoading: Boolean = true,
    val categories: List<PickerCategoryUi> = emptyList(),
    val category: PickerCategoryUi? = null,
    val exercises: List<PickerExerciseUi> = emptyList(),
    val isLimitedToType: Boolean = false,
) {
    /** True while the picker shows something below the category list, so back steps up instead of leaving. */
    val canStepBack: Boolean get() = mode != PickerMode.CATEGORIES

    val showsSearchField: Boolean get() = mode != PickerMode.CATEGORY_EXERCISES
}

data class PickerCategoryUi(
    val id: Long,
    val name: String,
    val color: Int,
)

/** One exercise in a list. [categoryName] and [categoryColor] are set in search results, where categories mix. */
data class PickerExerciseUi(
    val id: Long,
    val name: String,
    val categoryName: String?,
    val categoryColor: Int?,
)
