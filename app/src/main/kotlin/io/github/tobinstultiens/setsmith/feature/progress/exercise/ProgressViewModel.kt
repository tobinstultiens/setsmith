package io.github.tobinstultiens.setsmith.feature.progress.exercise

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.navigation.ProgressKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The tabs of the progress screen of one exercise. */
enum class ProgressTab {
    RECORDS,
    STATISTICS,
    GOALS,
    ;

    companion object {
        /**
         * The tabs that apply to an exercise of [type], in order: only a weight-and-reps exercise has records; the
         * statistics and the goals apply to every type.
         */
        fun tabsFor(type: ExerciseType): List<ProgressTab> =
            if (type == ExerciseType.WEIGHT_AND_REPS) entries.toList() else listOf(STATISTICS, GOALS)
    }
}

/**
 * What the progress screen's frame shows: the exercise's name and category in the bar, the [tabs] that apply to its
 * type (empty while it loads) and the [selected] one.
 */
data class ProgressUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val categoryName: String? = null,
    val categoryColor: Int? = null,
    val tabs: List<ProgressTab> = emptyList(),
    val selected: ProgressTab = ProgressTab.RECORDS,
)

/**
 * Drives the frame of the progress screen of one exercise (UI-07): which tabs it has and which is selected. The
 * selection is kept in [SavedStateHandle], so it survives rotation and the app being killed; until one is chosen it is
 * the first tab, which is Records when the exercise has them and Statistics otherwise. The three tabs have their own
 * ViewModels.
 */
@HiltViewModel(assistedFactory = ProgressViewModel.Factory::class)
class ProgressViewModel
    @AssistedInject
    constructor(
        @Assisted key: ProgressKey,
        private val savedState: SavedStateHandle,
        exercises: ExerciseRepository,
        categories: CategoryRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: ProgressKey): ProgressViewModel
        }

        private val exerciseId = key.exerciseId

        val uiState: StateFlow<ProgressUiState> =
            combine(
                exercises.observeExercises(),
                categories.observeCategories(),
                savedState.getStateFlow<String?>(KEY_TAB, null),
            ) { allExercises, allCategories, selectedName ->
                val exercise = allExercises.firstOrNull { it.id == exerciseId }
                if (exercise == null) {
                    ProgressUiState()
                } else {
                    val tabs = ProgressTab.tabsFor(exercise.type)
                    val category = allCategories.firstOrNull { it.id == exercise.categoryId }
                    ProgressUiState(
                        isLoading = false,
                        exerciseName = exercise.name,
                        categoryName = category?.name,
                        categoryColor = category?.color,
                        tabs = tabs,
                        selected = tabs.firstOrNull { it.name == selectedName } ?: tabs.first(),
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ProgressUiState())

        /** A tab was chosen. */
        fun onTabSelected(tab: ProgressTab) {
            savedState[KEY_TAB] = tab.name
        }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val KEY_TAB = "progressTab"
        }
    }
