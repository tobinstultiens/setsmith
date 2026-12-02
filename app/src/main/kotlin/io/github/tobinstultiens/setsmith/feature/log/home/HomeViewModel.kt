package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.calc.SetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val currentDate: CurrentDate,
        private val settings: SettingsRepository,
        private val workouts: WorkoutRepository,
        private val exercises: ExerciseRepository,
        private val categories: CategoryRepository,
    ) : ViewModel() {
        // State rather than a constant so day navigation (LOG-02) only has to call selectDate.
        private val selectedDate = MutableStateFlow(currentDate())

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<HomeUiState> =
            selectedDate
                .flatMapLatest { date -> stateFor(date) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(date = selectedDate.value))

        private fun stateFor(date: LocalDate) =
            combine(
                combine(
                    workouts.observeSetsOn(date),
                    exercises.observeExercises(),
                    categories.observeCategories(),
                    ::Triple,
                ),
                combine(settings.homeDisplayOptions, settings.unitSystem, settings.themeMode, ::Triple),
            ) { (sets, allExercises, allCategories), (options, unitSystem, themeMode) ->
                HomeUiState(
                    date = date,
                    relativeDay = RelativeDay.of(date, currentDate()),
                    isLoading = false,
                    exercises = exerciseList(sets, allExercises, allCategories, options),
                    unitSystem = unitSystem,
                    themeMode = themeMode,
                )
            }

        /** Shows the workout of [date]. */
        fun selectDate(date: LocalDate) {
            selectedDate.value = date
        }

        /**
         * Switches to the next theme choice: follow system, light, dark, and around again.
         * A stand-in until the settings screen (SET-01) offers the choice.
         */
        fun onThemeClick() {
            val modes = ThemeMode.entries
            val next = modes[(modes.indexOf(uiState.value.themeMode) + 1) % modes.size]
            viewModelScope.launch { settings.setThemeMode(next) }
        }

        /** Groups the day's sets (already in workout order) per exercise; an exercise without sets does not appear. */
        private fun exerciseList(
            sets: List<WorkoutSet>,
            allExercises: List<Exercise>,
            allCategories: List<Category>,
            options: HomeDisplayOptions,
        ): List<HomeExerciseUi> {
            val exercisesById = allExercises.associateBy { it.id }
            val categoriesById = allCategories.associateBy { it.id }
            return sets
                .groupBy { it.exerciseId }
                .mapNotNull { (exerciseId, exerciseSets) ->
                    val exercise = exercisesById[exerciseId] ?: return@mapNotNull null
                    val category = categoriesById[exercise.categoryId]
                    HomeExerciseUi(
                        exerciseId = exercise.id,
                        name = exercise.name,
                        type = exercise.type,
                        categoryName = category?.name?.takeIf { options.showCategoryName },
                        categoryColor = category?.color?.takeIf { options.showCategoryColor },
                        sets = SetSelection.select(exerciseSets, options),
                    )
                }
        }
    }
