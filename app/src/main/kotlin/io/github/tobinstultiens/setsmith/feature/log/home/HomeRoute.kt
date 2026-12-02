package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.AddExerciseKey
import io.github.tobinstultiens.setsmith.navigation.AnalysisKey
import io.github.tobinstultiens.setsmith.navigation.BodyTrackerKey
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
import io.github.tobinstultiens.setsmith.navigation.SettingsKey
import io.github.tobinstultiens.setsmith.navigation.ToolsKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey

/** Entry point of the home feature: obtains the ViewModel and turns taps into navigation keys. */
@Composable
fun HomeRoute(
    onNavigate: (NavKey) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // A screen left open overnight must not keep calling the old day "Today".
    LifecycleEventEffect(Lifecycle.Event.ON_START, onEvent = viewModel::onScreenStarted)
    HomeScreen(
        state = state,
        onPreviousDayClick = viewModel::onPreviousDay,
        onNextDayClick = viewModel::onNextDay,
        onTodayClick = viewModel::onTodayClick,
        onCalendarClick = { onNavigate(CalendarKey) },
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
    )
}
