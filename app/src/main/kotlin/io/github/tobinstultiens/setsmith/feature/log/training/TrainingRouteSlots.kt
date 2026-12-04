package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.RecordHistoryViewModel

/** The History tab of the training screen: its sets open for editing here, its trophies the record history. */
@Composable
internal fun HistoryTabSlot(
    key: TrainingKey,
    history: HistoryViewModel,
    training: TrainingViewModel,
    onNavigate: (NavKey) -> Unit,
    showTrack: () -> Unit,
    onRecordClick: (Int) -> Unit,
) = HistoryRoute(
    key = key,
    viewModel = history,
    onEditHere = training::onEditSet,
    onNavigate = onNavigate,
    showTrack = showTrack,
    onRecordClick = onRecordClick,
)

/** The Graph tab of the training screen; its "Go to day" opens the home screen on that day. */
@Composable
internal fun GraphTabSlot(
    graph: GraphViewModel,
    onNavigate: (NavKey) -> Unit,
) = GraphRoute(viewModel = graph, onGoToDay = { date -> onNavigate(HomeKey(date = date)) })

@Composable
internal fun hiltHistoryViewModel(key: TrainingKey) =
    hiltViewModel<HistoryViewModel, HistoryViewModel.Factory>(creationCallback = { it.create(key) })

@Composable
internal fun hiltGraphViewModel(key: TrainingKey) =
    hiltViewModel<GraphViewModel, GraphViewModel.Factory>(creationCallback = { it.create(key) })

@Composable
internal fun hiltRecordHistoryViewModel(exerciseId: Long) =
    hiltViewModel<RecordHistoryViewModel, RecordHistoryViewModel.Factory>(creationCallback = { it.create(exerciseId) })
