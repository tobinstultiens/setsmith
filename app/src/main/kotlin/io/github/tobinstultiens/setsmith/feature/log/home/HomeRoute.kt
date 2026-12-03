package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.navigation.AddExerciseKey
import io.github.tobinstultiens.setsmith.navigation.AnalysisKey
import io.github.tobinstultiens.setsmith.navigation.BodyTrackerKey
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import io.github.tobinstultiens.setsmith.navigation.LocalExercisePickResults
import io.github.tobinstultiens.setsmith.navigation.PickExerciseKey
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
import io.github.tobinstultiens.setsmith.navigation.SettingsKey
import io.github.tobinstultiens.setsmith.navigation.ToolsKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey

/** The request name under which the exercise picker returns the exercise that replaces a selected one. */
internal const val REPLACE_EXERCISE_REQUEST = "home-replace-exercise"

/**
 * Entry point of the home feature: obtains the ViewModel for [key] and turns taps into navigation keys. The key may
 * carry the day to open on (the calendar's "Go to day"); the ViewModel starts on it. "Replace" in selection mode
 * opens the exercise picker limited to the selected exercise's type, and the exercise chosen there replaces it.
 */
@Composable
fun HomeRoute(
    onNavigate: (NavKey) -> Unit,
    key: HomeKey = HomeKey(),
    viewModel: HomeViewModel =
        hiltViewModel<HomeViewModel, HomeViewModel.Factory>(creationCallback = { factory -> factory.create(key) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // A screen left open overnight must not keep calling the old day "Today".
    LifecycleEventEffect(Lifecycle.Event.ON_START, onEvent = viewModel::onScreenStarted)
    val pickResults = LocalExercisePickResults.current
    val replacement = pickResults.peek(REPLACE_EXERCISE_REQUEST)
    LaunchedEffect(replacement) {
        if (replacement != null) {
            viewModel.onReplacementPicked(replacement)
            pickResults.consume(REPLACE_EXERCISE_REQUEST)
        }
    }
    HomeScreen(
        state = state,
        onPreviousDayClick = viewModel::onPreviousDay,
        onNextDayClick = viewModel::onNextDay,
        onTodayClick = viewModel::onTodayClick,
        onCalendarClick = { onNavigate(CalendarKey()) },
        onAddExerciseClick = { onNavigate(AddExerciseKey(state.date.toString())) },
        onExerciseClick = { exerciseId -> onNavigate(TrainingKey(exerciseId, state.date.toString())) },
        onMenuItemClick = { item ->
            onNavigate(
                when (item) {
                    HomeMenuItem.Routines -> RoutinesKey
                    HomeMenuItem.BodyTracker -> BodyTrackerKey
                    HomeMenuItem.Analysis -> AnalysisKey
                    HomeMenuItem.Tools -> ToolsKey
                    HomeMenuItem.Settings -> SettingsKey
                },
            )
        },
        onThemeClick = viewModel::onThemeClick,
        onCommentWorkoutClick = viewModel::onCommentWorkoutClick,
        onCommentChange = viewModel::onCommentChange,
        onCommentSave = viewModel::onCommentSave,
        onCommentDelete = viewModel::onCommentDelete,
        onCommentDismiss = viewModel::onCommentDismiss,
        selection =
            HomeSelectionActions(
                onLongClick = viewModel::onExerciseLongClick,
                onToggle = viewModel::onExerciseSelectionToggle,
                onClose = viewModel::onCloseSelection,
                onReorderClick = viewModel::onReorderClick,
                onReorderDone = viewModel::onReorderDone,
                onExercisesReorder = viewModel::onExercisesReorder,
                onExerciseMove = viewModel::onExerciseMove,
                onReplaceClick = { exerciseId ->
                    state.exercises.firstOrNull { it.exerciseId == exerciseId }?.let { replaced ->
                        viewModel.onReplaceStarted(exerciseId)
                        // Only exercises of the same type, never the replaced one itself (ExerciseReplacement).
                        val filter = ExerciseFilter(type = replaced.type, excludedId = exerciseId)
                        onNavigate(PickExerciseKey.limitedTo(REPLACE_EXERCISE_REQUEST, filter))
                    }
                },
                onDeleteClick = viewModel::onDeleteClick,
                onDeleteConfirm = viewModel::onDeleteConfirm,
                onDeleteDismiss = viewModel::onDeleteDismiss,
            ),
    )
}
