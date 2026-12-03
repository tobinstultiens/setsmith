package io.github.tobinstultiens.setsmith.feature.log.copy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.navigation.CopyWorkoutKey

/**
 * Entry point of the copy screen (LOG-08): obtains the ViewModel for [key] and goes back to the home screen, which
 * still shows the target day, once the sets were copied.
 */
@Composable
fun CopyWorkoutRoute(
    key: CopyWorkoutKey,
    onBack: () -> Unit,
    viewModel: CopyWorkoutViewModel =
        hiltViewModel<CopyWorkoutViewModel, CopyWorkoutViewModel.Factory>(creationCallback = { it.create(key) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val back by rememberUpdatedState(onBack)
    LaunchedEffect(state.isFinished) {
        if (state.isFinished) back()
    }
    CopyWorkoutScreen(
        state = state,
        actions =
            CopyWorkoutActions(
                onBack = onBack,
                onSetTickChange = viewModel::onSetTickChange,
                onExerciseTickToggle = viewModel::onExerciseTickToggle,
                onSetClick = viewModel::onSetClick,
                onCopyClick = viewModel::onCopyClick,
                onMessageShown = viewModel::onMessageShown,
                editor =
                    CopySetEditorActions(
                        onWeightChange = viewModel::onWeightChange,
                        onRepsChange = viewModel::onRepsChange,
                        onDistanceChange = viewModel::onDistanceChange,
                        onDistanceUnitChange = viewModel::onDistanceUnitChange,
                        onDurationChange = viewModel::onDurationChange,
                        onDone = viewModel::onEditorDone,
                        onReset = viewModel::onEditorReset,
                        onDismiss = viewModel::onEditorDismiss,
                    ),
            ),
    )
}
