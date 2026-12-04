package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import io.github.tobinstultiens.setsmith.navigation.ExerciseOverviewKey
import io.github.tobinstultiens.setsmith.navigation.ManageCategoriesKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey

/**
 * Entry point of the exercise picker: obtains the ViewModel and turns the choice of an exercise into the
 * training key for [date]. Back steps up inside the picker first and leaves it from the category list.
 * [onNavigate] opens category management, the exercise editor and an exercise's overview on top of the picker.
 */
@Composable
fun ExercisePickerRoute(
    date: String,
    onExerciseChosen: (NavKey) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    viewModel: ExercisePickerViewModel = pickerViewModel(ExerciseFilter()),
) {
    ExercisePickerRoute(
        onExercisePicked = { exerciseId -> onExerciseChosen(TrainingKey(exerciseId, date)) },
        onNavigate = onNavigate,
        onBack = onBack,
        viewModel = viewModel,
    )
}

/**
 * The exercise picker in "choose and return" mode: search, the category list, "New exercise" and "Edit exercise"
 * work as when logging, and the chosen exercise's id goes to [onExercisePicked] (a routine day adds it, the home
 * screen replaces an exercise with it). Only the exercises [filter] accepts are listed.
 */
@Composable
fun ExercisePickerRoute(
    onExercisePicked: (exerciseId: Long) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    filter: ExerciseFilter = ExerciseFilter(),
    viewModel: ExercisePickerViewModel = pickerViewModel(filter),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(enabled = state.canStepBack, onBack = viewModel::onStepBack)
    ExercisePickerScreen(
        state = state,
        onBackClick = { if (state.canStepBack) viewModel.onStepBack() else onBack() },
        onQueryChange = viewModel::onQueryChange,
        onCategoryClick = viewModel::onCategoryClick,
        onExerciseClick = onExercisePicked,
        onEditCategoriesClick = { onNavigate(ManageCategoriesKey) },
        onNewExerciseClick = {
            onNavigate(ExerciseEditorKey(categoryId = state.category?.id ?: ExerciseEditorKey.NO_CATEGORY))
        },
        onEditExerciseClick = { exerciseId -> onNavigate(ExerciseEditorKey(exerciseId = exerciseId)) },
        onFavouriteChange = viewModel::onFavouriteChange,
        onViewHistoryClick = { exerciseId -> onNavigate(ExerciseOverviewKey(exerciseId)) },
        onShowUsageChange = viewModel::onShowUsageChange,
    )
}

/** The picker's ViewModel of this navigation entry, listing what [filter] accepts. */
@Composable
private fun pickerViewModel(filter: ExerciseFilter): ExercisePickerViewModel =
    hiltViewModel<ExercisePickerViewModel, ExercisePickerViewModel.Factory>(
        creationCallback = { factory -> factory.create(filter) },
    )
