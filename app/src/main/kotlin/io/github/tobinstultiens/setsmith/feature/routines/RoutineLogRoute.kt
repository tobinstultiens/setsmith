package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.navigation.LogRoutineDayKey

/**
 * The review of "Log all" (RTN-03). Once the sets are logged the home screen opens on the day they were logged to,
 * and everything above it is closed.
 */
@Composable
fun LogRoutineDayRoute(
    key: LogRoutineDayKey,
    viewModel: LogRoutineDayViewModel,
    onBack: () -> Unit,
    onGoToDay: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isLogged) {
        if (state.isLogged) {
            viewModel.onLoggedShown()
            onGoToDay(key.date)
        }
    }
    LogRoutineDayScreen(
        state = state,
        actions =
            LogRoutineDayActions(
                onBack = onBack,
                onExerciseTickChange = viewModel::onExerciseTickChange,
                onSetTickChange = viewModel::onSetTickChange,
                onSetClick = viewModel::onSetClick,
                editor =
                    SetEntryActions(
                        onWeightChange = viewModel::onWeightChange,
                        onRepsChange = viewModel::onRepsChange,
                        onDistanceChange = viewModel::onDistanceChange,
                        onDistanceUnitChange = viewModel::onDistanceUnitChange,
                        onDurationChange = viewModel::onDurationChange,
                    ),
                onEditorDone = viewModel::onEditorDone,
                onEditorDismiss = viewModel::onEditorDismiss,
                onSave = viewModel::onSave,
                onNothingLoggedShown = viewModel::onNothingLoggedShown,
            ),
    )
}
