package io.github.tobinstultiens.setsmith.feature.log.picker

import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage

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
 *
 * [favourites] are the starred exercises the filter accepts, by name, listed above the categories in
 * [PickerMode.CATEGORIES] (EXR-03); search results list favourites first. [showUsage] is the menu option "Show workout
 * count and last use": every exercise row then has its [PickerExerciseUi.usage] line.
 *
 * [equipmentChips] are the row of equipment chips (EQP-03), "All" first, each with its number for what is being
 * looked at; the lists hold only what the chosen chips accept. [isEmptyForEquipment] is true when the chosen chips
 * leave nothing of a list that has something, which the picker says with a way to show all equipment again.
 */
data class ExercisePickerUiState(
    val mode: PickerMode = PickerMode.CATEGORIES,
    val query: String = "",
    val isLoading: Boolean = true,
    val categories: List<PickerCategoryUi> = emptyList(),
    val category: PickerCategoryUi? = null,
    val exercises: List<PickerExerciseUi> = emptyList(),
    val isLimitedToType: Boolean = false,
    val favourites: List<PickerExerciseUi> = emptyList(),
    val showUsage: Boolean = false,
    val equipmentChips: List<EquipmentChipUi> = emptyList(),
    val isEmptyForEquipment: Boolean = false,
) {
    /** True while the picker shows something below the category list, so back steps up instead of leaving. */
    val canStepBack: Boolean get() = mode != PickerMode.CATEGORIES

    val showsSearchField: Boolean get() = mode != PickerMode.CATEGORY_EXERCISES
}

/** A category row: its colour and name, and [count], how many of its exercises the chosen chips accept. */
data class PickerCategoryUi(
    val id: Long,
    val name: String,
    val color: Int,
    val count: Int = 0,
)

/**
 * One chip of the equipment row (EQP-03): [choice] is its equipment, null for "All"; [count] is how many exercises of
 * what is being looked at have it (all of them for "All"); [isSelected] whether it is chosen ("All" while no other
 * chip is).
 */
data class EquipmentChipUi(
    val choice: EquipmentChoice?,
    val count: Int,
    val isSelected: Boolean,
)

/**
 * One exercise in a list. [categoryName] and [categoryColor] are set in search results and favourites, where
 * categories mix. [isFavourite] is its star. [usage] is how many workouts it was logged in and when last, null when
 * it never was; it is only read while the usage line is switched on.
 */
data class PickerExerciseUi(
    val id: Long,
    val name: String,
    val categoryName: String?,
    val categoryColor: Int?,
    val isFavourite: Boolean = false,
    val usage: ExerciseUsage? = null,
)

/**
 * The callbacks of an exercise row: choose it (the row), its star, and "Edit exercise" and "View history" in its menu.
 */
internal data class PickerRowActions(
    val onExerciseClick: (Long) -> Unit,
    val onEditExerciseClick: (Long) -> Unit,
    val onFavouriteChange: (Long, Boolean) -> Unit,
    val onViewHistoryClick: (Long) -> Unit,
)
