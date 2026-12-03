package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.OneRepMaxCalculatorKey
import io.github.tobinstultiens.setsmith.navigation.RecordsKey
import io.github.tobinstultiens.setsmith.navigation.SetCalculatorKey
import io.github.tobinstultiens.setsmith.navigation.StatisticsKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey

/**
 * Entry point of the training feature: obtains the ViewModel for [key] and connects it to the screen.
 * [onNavigate] opens another key (a set of another day, from the history). [historyViewModel] is only called when
 * the History tab is shown.
 * Another exercise of the same day (from the exercise list or the "next exercise" question) is opened through [onNavigate].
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
        onRecordNoticeShown = viewModel::onRecordNoticeShown,
        onRecordsClick = { onNavigate(RecordsKey(key.exerciseId)) },
        onOneRepMaxClick = { onNavigate(OneRepMaxCalculatorKey(key.exerciseId, key.date, state.selectedSetId)) },
        onSetCalculatorClick = { onNavigate(SetCalculatorKey(key.exerciseId, key.date)) },
        onStatisticsClick = { onNavigate(StatisticsKey(key.exerciseId, key.date)) },
        historyTab = { showTrack ->
            HistoryRoute(
                key = key,
                viewModel = historyViewModel(),
                onEditHere = viewModel::onEditSet,
                onNavigate = onNavigate,
                showTrack = showTrack,
            )
        },
        onSetCompletedChange = viewModel::onSetCompletedChange,
        onExerciseClick = { exerciseId -> onNavigate(TrainingKey(exerciseId, key.date)) },
        onNextExerciseGo = { exerciseId ->
            viewModel.onNextExerciseAnswered()
            onNavigate(TrainingKey(exerciseId, key.date))
        },
        onNextExerciseStay = viewModel::onNextExerciseAnswered,
        reordering =
            TrainingReorderActions(
                onReorderSetsClick = viewModel::onReorderSetsClick,
                onSetsReorder = viewModel::onSetsReorder,
                onSetMove = viewModel::onSetMove,
                onExercisesReorder = viewModel::onExercisesReorder,
                onExerciseMove = viewModel::onExerciseMove,
            ),
    )
}
