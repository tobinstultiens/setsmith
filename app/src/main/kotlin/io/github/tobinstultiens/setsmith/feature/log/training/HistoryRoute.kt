package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import java.time.LocalDate

/**
 * Connects the History tab of the training screen for [key] to [viewModel]. A request to edit a set of the open day
 * goes to [onEditHere] and then to [showTrack]; a set of another day opens that day's training screen with the set
 * selected through [onNavigate], so back returns here. After copying, [showTrack] shows the new sets. A day's "View workout" opens the home
 * screen on that day, its "Edit sets" the training screen of that day. The trophy of a record set calls [onRecordClick] with its rep count, which opens the record history.
 */
@Composable
fun HistoryRoute(
    key: TrainingKey,
    viewModel: HistoryViewModel,
    onEditHere: (setId: Long) -> Unit,
    onNavigate: (NavKey) -> Unit,
    showTrack: () -> Unit,
    onRecordClick: (reps: Int) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.onShown() }
    LaunchedEffect(state.exit) {
        when (val exit = state.exit) {
            is HistoryExit.EditSet -> {
                if (exit.date.toString() == key.date) {
                    onEditHere(exit.setId)
                    showTrack()
                } else {
                    onNavigate(TrainingKey(key.exerciseId, exit.date.toString(), exit.setId))
                }
            }

            HistoryExit.ShowTrack -> {
                showTrack()
            }

            null -> {}
        }
        if (state.exit != null) viewModel.onExitHandled()
    }
    // Another day opens its training screen on the Track tab, so Back returns to this tab; the open day only switches.
    val editDay = { date: LocalDate ->
        if (date.toString() == key.date) showTrack() else onNavigate(TrainingKey(key.exerciseId, date.toString()))
    }
    HistoryTab(
        state = state,
        actions =
            HistoryActions(
                onDateClick = viewModel::onDateClick,
                onSetClick = viewModel::onSetClick,
                onSetLongClick = viewModel::onSetLongClick,
                onSelectionCancel = viewModel::onSelectionCancel,
                onDetailsDismiss = viewModel::onDetailsDismiss,
                onEditClick = viewModel::onEditClick,
                onCopyClick = viewModel::onCopyClick,
                onLoadMore = viewModel::onLoadMore,
                onGoToDayClick = { date -> onNavigate(HomeKey(date = date.toString())) },
                onEditDayClick = { date -> editDay(date) },
                onCopyDayClick = viewModel::onCopyDayClick,
                onCopySetClick = viewModel::onCopySetClick,
                onRecordClick = onRecordClick,
            ),
    )
}
