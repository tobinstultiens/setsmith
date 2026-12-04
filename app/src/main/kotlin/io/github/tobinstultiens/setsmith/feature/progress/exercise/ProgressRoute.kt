package io.github.tobinstultiens.setsmith.feature.progress.exercise

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsTab
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel
import io.github.tobinstultiens.setsmith.feature.progress.goals.goalsActions
import io.github.tobinstultiens.setsmith.feature.progress.records.RecordsTab
import io.github.tobinstultiens.setsmith.feature.progress.records.RecordsViewModel
import io.github.tobinstultiens.setsmith.feature.progress.records.rangeSummary
import io.github.tobinstultiens.setsmith.feature.progress.statistics.StatisticsTab
import io.github.tobinstultiens.setsmith.feature.progress.statistics.StatisticsViewModel
import io.github.tobinstultiens.setsmith.navigation.ProgressKey
import io.github.tobinstultiens.setsmith.shared.RecordHistorySheet
import io.github.tobinstultiens.setsmith.shared.RecordHistoryViewModel

/**
 * Entry point of the progress screen of one exercise (UI-07): the frame's ViewModel for [key] and the three tabs, which
 * are the exercise's records, statistics and goals. The three belong to the one progress feature, so this host
 * composes their tab content directly; each tab's ViewModel is obtained only while the exercise's type has that tab.
 * Tapping a rep count of the actual records opens its record history ([recordHistoryViewModel]), limited to the dates
 * of the records' range; "Go to day" of the history, of a statistic's set and of a goal's set goes to [onGoToDay] with
 * the ISO date.
 */
@Composable
fun ProgressRoute(
    key: ProgressKey,
    onGoToDay: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: ProgressViewModel =
        hiltViewModel<ProgressViewModel, ProgressViewModel.Factory>(creationCallback = { it.create(key) }),
    recordsViewModel: @Composable () -> RecordsViewModel = {
        hiltViewModel<RecordsViewModel, RecordsViewModel.Factory>(creationCallback = { it.create(key) })
    },
    statisticsViewModel: @Composable () -> StatisticsViewModel = {
        hiltViewModel<StatisticsViewModel, StatisticsViewModel.Factory>(creationCallback = { it.create(key) })
    },
    goalsViewModel: @Composable () -> GoalsViewModel = {
        hiltViewModel<GoalsViewModel, GoalsViewModel.Factory>(creationCallback = { it.create(key.exerciseId) })
    },
    recordHistoryViewModel: @Composable () -> RecordHistoryViewModel = {
        hiltViewModel<RecordHistoryViewModel, RecordHistoryViewModel.Factory>(
            creationCallback = { it.create(key.exerciseId) },
        )
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var rangeOpen by rememberSaveable { mutableStateOf(false) }
    val records = if (ProgressTab.RECORDS in state.tabs) recordsViewModel() else null
    val recordsState = records?.uiState?.collectAsStateWithLifecycle()?.value
    val statistics = if (ProgressTab.STATISTICS in state.tabs) statisticsViewModel() else null
    val goals = if (ProgressTab.GOALS in state.tabs) goalsViewModel() else null
    val recordHistory = recordHistoryViewModel()
    val recordHistoryState by recordHistory.uiState.collectAsStateWithLifecycle()
    val barAction =
        when (state.selected) {
            ProgressTab.RECORDS -> {
                recordsState?.let {
                    val range = rangeSummary(it.start, it.end)
                    TopBarAction(
                        SetsmithIcons.Calendar,
                        stringResource(R.string.records_range_action, range),
                    ) { rangeOpen = true }
                }
            }

            ProgressTab.STATISTICS -> {
                null
            }

            ProgressTab.GOALS -> {
                goals?.let {
                    TopBarAction(SetsmithIcons.Add, stringResource(R.string.goals_add)) { it.onAddClick() }
                }
            }
        }
    ProgressScreen(
        state = state,
        onBackClick = onBack,
        onTabClick = viewModel::onTabSelected,
        barAction = barAction,
    ) { tab ->
        when (tab) {
            ProgressTab.RECORDS -> {
                if (records != null && recordsState != null) {
                    RecordsTab(
                        state = recordsState,
                        rangeOpen = rangeOpen,
                        onRangeDismiss = { rangeOpen = false },
                        onStartChange = records::onStartChange,
                        onEndChange = records::onEndChange,
                        onRecordClick = { reps -> recordHistory.onOpen(reps, recordsState.start, recordsState.end) },
                    )
                }
            }

            ProgressTab.STATISTICS -> {
                if (statistics != null) StatisticsTabRoute(statistics, onGoToDay)
            }

            ProgressTab.GOALS -> {
                if (goals != null) GoalsTabRoute(goals, onGoToDay)
            }
        }
    }
    RecordHistorySheet(
        state = recordHistoryState,
        onGoToDay = { date -> onGoToDay(date.toString()) },
        onDismiss = recordHistory::onDismiss,
    )
}

@Composable
private fun StatisticsTabRoute(
    viewModel: StatisticsViewModel,
    onGoToDay: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatisticsTab(
        state = state,
        onPeriodChange = viewModel::onPeriodChange,
        onStartChange = viewModel::onStartChange,
        onEndChange = viewModel::onEndChange,
        onStatisticClick = viewModel::onStatisticClick,
        onPanelDismiss = viewModel::onPanelDismiss,
        onGoToDay = { date -> onGoToDay(date.toString()) },
    )
}

@Composable
private fun GoalsTabRoute(
    viewModel: GoalsViewModel,
    onGoToDay: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The exercise is the tab's own: there is nothing to pick, and no back button of its own.
    GoalsTab(
        state = state,
        actions =
            goalsActions(
                viewModel,
                onBack = {},
                onAdd = viewModel::onAddClick,
                onPickExercise = {},
                onGoToDay = onGoToDay,
            ),
    )
}
