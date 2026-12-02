package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey

/**
 * Entry point of the training feature: obtains the ViewModel for [key] and connects it to the screen.
 * [onNavigate] opens another key (a set of another day, from the history). [historyViewModel] is only called when
 * the History tab is shown.
 */
@Composable
fun TrainingRoute(
    key: TrainingKey,
    onBack: () -> Unit,
    onNavigate: (NavKey) -> Unit,
    viewModel: TrainingViewModel =
        hiltViewModel<TrainingViewModel, TrainingViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
    historyViewModel: @Composable () -> HistoryViewModel = {
        hiltViewModel<HistoryViewModel, HistoryViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        )
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TrainingScreen(
        state = state,
        onBackClick = onBack,
        onWeightChange = viewModel::onWeightChange,
        onRepsChange = viewModel::onRepsChange,
        onDistanceChange = viewModel::onDistanceChange,
        onDistanceUnitChange = viewModel::onDistanceUnitChange,
        onDurationChange = viewModel::onDurationChange,
        onSaveClick = viewModel::onSaveClick,
        onClearClick = viewModel::onClearClick,
        onUpdateClick = viewModel::onUpdateClick,
        onDeleteClick = viewModel::onDeleteClick,
        onDeleteConfirm = viewModel::onDeleteConfirm,
        onDeleteDismiss = viewModel::onDeleteDismiss,
        onSetClick = viewModel::onSetClick,
        onCommentClick = viewModel::onCommentClick,
        onCommentChange = viewModel::onCommentChange,
        onCommentSave = viewModel::onCommentSave,
        onCommentDelete = viewModel::onCommentDelete,
        onCommentDismiss = viewModel::onCommentDismiss,
        historyTab = { showTrack ->
            HistoryRoute(
                key = key,
                viewModel = historyViewModel(),
                onEditHere = viewModel::onEditSet,
                onNavigate = onNavigate,
                showTrack = showTrack,
            )
        },
    )
}
