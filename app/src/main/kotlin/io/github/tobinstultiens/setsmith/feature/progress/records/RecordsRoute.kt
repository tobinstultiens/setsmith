package io.github.tobinstultiens.setsmith.feature.progress.records

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.RecordsKey
import io.github.tobinstultiens.setsmith.navigation.StatisticsKey
import io.github.tobinstultiens.setsmith.shared.RecordHistorySheet
import io.github.tobinstultiens.setsmith.shared.RecordHistoryViewModel

/**
 * Entry point of the records screen: obtains the ViewModel for [key] and connects it to the screen. Tapping a rep count
 * of the actual records opens its record history ([recordHistoryViewModel]), limited to the dates the screen is
 * limited to; the history's "Go to day" goes to [onGoToDay] with the ISO date. The menu's "Statistics" opens the
 * exercise's statistics through [onNavigate] (the trophy of the training screen leads here first).
 */
@Composable
fun RecordsRoute(
    key: RecordsKey,
    onGoToDay: (String) -> Unit,
    onBack: () -> Unit,
    onNavigate: (NavKey) -> Unit = {},
    viewModel: RecordsViewModel =
        hiltViewModel<RecordsViewModel, RecordsViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
    recordHistoryViewModel: @Composable () -> RecordHistoryViewModel = {
        hiltViewModel<RecordHistoryViewModel, RecordHistoryViewModel.Factory>(
            creationCallback = { factory -> factory.create(key.exerciseId) },
        )
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recordHistory = recordHistoryViewModel()
    val recordHistoryState by recordHistory.uiState.collectAsStateWithLifecycle()
    RecordsScreen(
        state = state,
        onBackClick = onBack,
        onStartChange = viewModel::onStartChange,
        onEndChange = viewModel::onEndChange,
        onRecordClick = { reps -> recordHistory.onOpen(reps, state.start, state.end) },
        onStatisticsClick = { onNavigate(StatisticsKey(key.exerciseId, key.date)) },
    )
    RecordHistorySheet(
        state = recordHistoryState,
        onGoToDay = { date -> onGoToDay(date.toString()) },
        onDismiss = recordHistory::onDismiss,
    )
}
