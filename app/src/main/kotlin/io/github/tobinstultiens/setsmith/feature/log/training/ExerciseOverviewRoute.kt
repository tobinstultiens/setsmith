package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.ExerciseOverviewKey
import io.github.tobinstultiens.setsmith.navigation.RecordsKey
import io.github.tobinstultiens.setsmith.navigation.StatisticsKey
import io.github.tobinstultiens.setsmith.shared.RecordHistorySheet
import io.github.tobinstultiens.setsmith.shared.RecordHistoryViewModel

/**
 * Entry point of the exercise overview: obtains the ViewModels for [key] and connects them to the screen. Records and
 * Statistics are opened through [onNavigate]; the statistics are relative to the exercise's most recent day, or have no
 * "workout" period when it was never logged. [onGoToDay] opens the home screen on a day of the history. The History and
 * Graph tabs are the training screen's own ([HistoryTab], [GraphRoute]) with their ViewModels created from the key,
 * called only when their tab is shown. The trophy of a record set in the History tab opens the record history
 * ([recordHistoryViewModel]); its "Go to day" goes to [onGoToDay] like the History tab's own.
 */
@Composable
fun ExerciseOverviewRoute(
    key: ExerciseOverviewKey,
    onBack: () -> Unit,
    onNavigate: (NavKey) -> Unit,
    onGoToDay: (String) -> Unit,
    viewModel: ExerciseOverviewViewModel =
        hiltViewModel<ExerciseOverviewViewModel, ExerciseOverviewViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
    historyViewModel: @Composable () -> HistoryViewModel = {
        hiltViewModel<HistoryViewModel, HistoryViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        )
    },
    graphViewModel: @Composable () -> GraphViewModel = {
        hiltViewModel<GraphViewModel, GraphViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        )
    },
    recordHistoryViewModel: @Composable () -> RecordHistoryViewModel = {
        hiltViewModel<RecordHistoryViewModel, RecordHistoryViewModel.Factory>(
            creationCallback = { factory -> factory.create(key.exerciseId) },
        )
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recordHistory = recordHistoryViewModel()
    val recordHistoryState by recordHistory.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    ExerciseOverviewScreen(
        state = state,
        actions =
            ExerciseOverviewActions(
                onBackClick = onBack,
                onTabChange = viewModel::onTabChange,
                onRecordsClick = { onNavigate(RecordsKey(key.exerciseId, state.latestDay?.toString())) },
                onStatisticsClick = { onNavigate(StatisticsKey(key.exerciseId, state.latestDay?.toString())) },
                notes =
                    TrainingNotesActions(
                        onOpen = viewModel::onNotesOpen,
                        onClose = viewModel::onNotesClose,
                        onEdit = viewModel::onNotesEdit,
                        onNotesChange = viewModel::onNotesDraftChange,
                        onLinkChange = viewModel::onLinkDraftChange,
                        onSave = viewModel::onNotesSave,
                        onOpenLink = { link -> openLink(context, link) },
                    ),
            ),
        historyTab = { OverviewHistory(historyViewModel(), onGoToDay, onRecordClick = { recordHistory.onOpen(it) }) },
        graphTab = { GraphRoute(viewModel = graphViewModel(), onGoToDay = onGoToDay) },
    )
    RecordHistorySheet(
        state = recordHistoryState,
        onGoToDay = { date -> onGoToDay(date.toString()) },
        onDismiss = recordHistory::onDismiss,
    )
}

/** The History tab of the overview: read-only, with "Go to day" on every workout. */
@Composable
private fun OverviewHistory(
    viewModel: HistoryViewModel,
    onGoToDay: (String) -> Unit,
    onRecordClick: (reps: Int) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.onShown() }
    HistoryTab(
        state = state,
        onDateClick = viewModel::onDateClick,
        onSetClick = viewModel::onSetClick,
        onDetailsDismiss = viewModel::onDetailsDismiss,
        onEditClick = viewModel::onEditClick,
        onSelectToggle = viewModel::onSelectToggle,
        onCopyClick = viewModel::onCopyClick,
        onLoadMore = viewModel::onLoadMore,
        onGoToDayClick = { date -> onGoToDay(date.toString()) },
        onRecordClick = onRecordClick,
    )
}
