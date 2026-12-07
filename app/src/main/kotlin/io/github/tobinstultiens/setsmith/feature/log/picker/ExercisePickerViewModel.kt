package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentCounts
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFavourites
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseSearch
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives the exercise picker. Which category is open and the search text are kept in [SavedStateHandle], so
 * they survive the app being killed; the lists come from the repositories and update when they change. Categories
 * are listed in the order the user chose (alphabetical or by hand). Only the exercises [filter] accepts are
 * listed (in search results, in a category and among the favourites); by default that is every exercise.
 *
 * Favourites (EXR-03): the starred exercises are listed by name above the categories, and first in search results;
 * the star of a row is toggled here without leaving the list. The usage line (workouts and last use) is a setting; the
 * usage is only read while it is on.
 *
 * Equipment (EQP-03): the chosen chips are a stored setting, so every picker starts with the last choice. The rule
 * which exercises they accept and the numbers on the chips and category rows are `EquipmentFilter` and
 * `EquipmentCounts` in `:core:domain`.
 */
@HiltViewModel(assistedFactory = ExercisePickerViewModel.Factory::class)
class ExercisePickerViewModel
    @AssistedInject
    constructor(
        private val savedState: SavedStateHandle,
        orderedCategories: ObserveCategoriesInOrderUseCase,
        private val exercises: ExerciseRepository,
        private val settings: SettingsRepository,
        @Assisted private val filter: ExerciseFilter = ExerciseFilter(),
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(filter: ExerciseFilter): ExercisePickerViewModel
        }

        private val categories: Flow<List<Category>> = orderedCategories().map { it.categories }
        private val openCategoryId = savedState.getStateFlow<Long?>(KEY_CATEGORY, null)
        private val query = savedState.getStateFlow(KEY_QUERY, "")
        private val equipment: Flow<EquipmentFilter> = settings.pickerEquipment

        // The usage of every exercise while the usage line is on (null while it is off): one query for all of them.
        @OptIn(ExperimentalCoroutinesApi::class)
        private val usage: Flow<Map<Long, ExerciseUsage>?> =
            settings.showExerciseUsage.flatMapLatest { show ->
                if (show) exercises.observeExerciseUsage() else flowOf(null)
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<ExercisePickerUiState> =
            combine(openCategoryId, query, ::Pair)
                .flatMapLatest { (categoryId, text) ->
                    combine(stateFor(categoryId, text), usage) { state, usage -> state.withUsage(usage) }
                }.stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5_000),
                    ExercisePickerUiState(query = query.value, isLimitedToType = filter.type != null),
                )

        // Every list below is first limited by [filter] (the type of a replaced exercise), then by the chosen
        // equipment; the chips count what [filter] and the search text leave, whatever equipment is chosen (EQP-03).
        private fun stateFor(
            categoryId: Long?,
            text: String,
        ): Flow<ExercisePickerUiState> =
            when {
                text.isNotBlank() -> {
                    combine(categories, exercises.observeExercises(), equipment) { allCategories, all, chosen ->
                        val categoriesById = allCategories.associateBy { it.id }
                        val matches = ExerciseSearch.filter(filter.apply(all), text)
                        val shown = chosen.apply(matches)
                        ExercisePickerUiState(
                            mode = PickerMode.SEARCH_RESULTS,
                            query = text,
                            isLoading = false,
                            isLimitedToType = filter.type != null,
                            exercises = ExerciseFavourites.favouritesFirst(shown).map { it.toUi(categoriesById) },
                            equipmentChips = chips(chosen, matches),
                            isEmptyForEquipment = shown.isEmpty() && matches.isNotEmpty(),
                        )
                    }
                }

                categoryId != null -> {
                    combine(
                        categories,
                        exercises.observeExercisesInCategory(categoryId),
                        equipment,
                    ) { allCategories, inCategory, chosen ->
                        val open = allCategories.firstOrNull { it.id == categoryId }
                        if (open == null) {
                            categoryList(allCategories, text, chosen)
                        } else {
                            val offered = filter.apply(inCategory)
                            val shown = chosen.apply(offered)
                            ExercisePickerUiState(
                                mode = PickerMode.CATEGORY_EXERCISES,
                                query = text,
                                isLoading = false,
                                category = open.toUi(shown.size),
                                isLimitedToType = filter.type != null,
                                exercises = shown.map { it.toUi(emptyMap()) },
                                equipmentChips = chips(chosen, offered),
                                isEmptyForEquipment = shown.isEmpty() && offered.isNotEmpty(),
                            )
                        }
                    }
                }

                else -> {
                    combine(categories, exercises.observeExercises(), equipment) { allCategories, all, chosen ->
                        categoryList(allCategories, text, chosen, all)
                    }
                }
            }

        private fun categoryList(
            all: List<Category>,
            text: String,
            chosen: EquipmentFilter,
            allExercises: List<Exercise> = emptyList(),
        ): ExercisePickerUiState {
            val categoriesById = all.associateBy { it.id }
            val offered = filter.apply(allExercises)
            val counts = chosen.countsByCategory(offered)
            // While chips are chosen, a category without a match is not listed.
            val categories = all.map { it.toUi(counts[it.id] ?: 0) }.filter { chosen.isAll || it.count > 0 }
            // Only the favourites the filters accept (choosing an exercise of one type lists only those).
            val favourites = ExerciseFavourites.favourites(chosen.apply(offered))
            return ExercisePickerUiState(
                mode = PickerMode.CATEGORIES,
                query = text,
                isLoading = false,
                isLimitedToType = filter.type != null,
                categories = categories,
                favourites = favourites.map { it.toUi(categoriesById) },
                equipmentChips = chips(chosen, offered),
                isEmptyForEquipment = categories.isEmpty() && favourites.isEmpty() && offered.isNotEmpty(),
            )
        }

        /** The chips, "All" first, with their numbers for [looked] (what is being looked at) and [chosen] marked. */
        private fun chips(
            chosen: EquipmentFilter,
            looked: List<Exercise>,
        ): List<EquipmentChipUi> {
            val counts = EquipmentCounts.of(looked)
            return listOf(EquipmentChipUi(null, counts.all, chosen.isAll)) +
                EquipmentChoice.entries.map { EquipmentChipUi(it, counts[it], it in chosen.chosen) }
        }

        private fun Category.toUi(count: Int = 0) = PickerCategoryUi(id = id, name = name, color = color, count = count)

        /** A row of [this] exercise; its category is named when [categoriesById] has it (lists of mixed categories). */
        private fun Exercise.toUi(categoriesById: Map<Long, Category>): PickerExerciseUi {
            val category = categoriesById[categoryId]
            return PickerExerciseUi(id, name, category?.name, category?.color, isFavourite = isFavourite)
        }

        private fun ExercisePickerUiState.withUsage(usage: Map<Long, ExerciseUsage>?): ExercisePickerUiState =
            if (usage == null) {
                this
            } else {
                copy(
                    showUsage = true,
                    exercises = exercises.map { it.copy(usage = usage[it.id]) },
                    favourites = favourites.map { it.copy(usage = usage[it.id]) },
                )
            }

        /** Stars or unstars an exercise; the lists follow from the stored star. */
        fun onFavouriteChange(
            exerciseId: Long,
            isFavourite: Boolean,
        ) {
            viewModelScope.launch { exercises.setFavourite(exerciseId, isFavourite) }
        }

        /** Switches the usage line of every exercise row on or off; stored as a setting. */
        fun onShowUsageChange(show: Boolean) {
            viewModelScope.launch { settings.setShowExerciseUsage(show) }
        }

        /**
         * A tap on an equipment chip (EQP-03): [choice] is chosen when it was not and dropped when it was; "All"
         * (null) drops every other chip. Stored as a setting, so every picker opened later starts with it.
         */
        fun onEquipmentClick(choice: EquipmentChoice?) {
            viewModelScope.launch {
                val current = equipment.first()
                settings.setPickerEquipment(if (choice == null) EquipmentFilter.ALL else current.toggled(choice))
            }
        }

        /** Opens the exercises of a category and clears the search text. */
        fun onCategoryClick(categoryId: Long) {
            savedState[KEY_QUERY] = ""
            savedState[KEY_CATEGORY] = categoryId
        }

        /** Searches all categories; a blank [text] returns to the category list. */
        fun onQueryChange(text: String) {
            savedState[KEY_QUERY] = text
        }

        /** Steps up one level: from search results or a category's exercises to the category list. */
        fun onStepBack() {
            savedState[KEY_QUERY] = ""
            savedState[KEY_CATEGORY] = null
        }

        private companion object {
            const val KEY_CATEGORY = "category"
            const val KEY_QUERY = "query"
        }
    }
