package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseSearch
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Drives the exercise picker. Which category is open and the search text are kept in [SavedStateHandle], so
 * they survive the app being killed; the lists come from the repositories and update when they change. Categories
 * are listed in the order the user chose (alphabetical or by hand). Only the exercises [filter] accepts are
 * listed (in search results and in a category); by default that is every exercise.
 */
@HiltViewModel(assistedFactory = ExercisePickerViewModel.Factory::class)
class ExercisePickerViewModel
    @AssistedInject
    constructor(
        private val savedState: SavedStateHandle,
        orderedCategories: ObserveCategoriesInOrderUseCase,
        private val exercises: ExerciseRepository,
        @Assisted private val filter: ExerciseFilter = ExerciseFilter(),
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(filter: ExerciseFilter): ExercisePickerViewModel
        }

        private val categories: Flow<List<Category>> = orderedCategories().map { it.categories }
        private val openCategoryId = savedState.getStateFlow<Long?>(KEY_CATEGORY, null)
        private val query = savedState.getStateFlow(KEY_QUERY, "")

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<ExercisePickerUiState> =
            combine(openCategoryId, query, ::Pair)
                .flatMapLatest { (categoryId, text) -> stateFor(categoryId, text) }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5_000),
                    ExercisePickerUiState(query = query.value, isLimitedToType = filter.type != null),
                )

        private fun stateFor(
            categoryId: Long?,
            text: String,
        ): Flow<ExercisePickerUiState> =
            when {
                text.isNotBlank() -> {
                    combine(categories, exercises.observeExercises()) { allCategories, all ->
                        val categoriesById = allCategories.associateBy { it.id }
                        ExercisePickerUiState(
                            mode = PickerMode.SEARCH_RESULTS,
                            query = text,
                            isLoading = false,
                            isLimitedToType = filter.type != null,
                            exercises =
                                ExerciseSearch.filter(filter.apply(all), text).map {
                                    val category = categoriesById[it.categoryId]
                                    PickerExerciseUi(it.id, it.name, category?.name, category?.color)
                                },
                        )
                    }
                }

                categoryId != null -> {
                    combine(
                        categories,
                        exercises.observeExercisesInCategory(categoryId),
                    ) { allCategories, inCategory ->
                        val open = allCategories.firstOrNull { it.id == categoryId }
                        if (open == null) {
                            categoryList(allCategories, text)
                        } else {
                            ExercisePickerUiState(
                                mode = PickerMode.CATEGORY_EXERCISES,
                                query = text,
                                isLoading = false,
                                category = open.toUi(),
                                isLimitedToType = filter.type != null,
                                exercises =
                                    filter.apply(inCategory).map { PickerExerciseUi(it.id, it.name, null, null) },
                            )
                        }
                    }
                }

                else -> {
                    categories.map { categoryList(it, text) }
                }
            }

        private fun categoryList(
            all: List<Category>,
            text: String,
        ) = ExercisePickerUiState(
            mode = PickerMode.CATEGORIES,
            query = text,
            isLoading = false,
            isLimitedToType = filter.type != null,
            categories = all.map { it.toUi() },
        )

        private fun Category.toUi() = PickerCategoryUi(id = id, name = name, color = color)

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
