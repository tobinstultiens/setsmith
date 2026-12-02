package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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
    HomeScreen(
        state = state,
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
    )
}
