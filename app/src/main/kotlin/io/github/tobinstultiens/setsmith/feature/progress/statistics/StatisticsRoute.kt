package io.github.tobinstultiens.setsmith.feature.progress.statistics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.navigation.StatisticsKey

/**
 * Entry point of the statistics screen: obtains the ViewModel for [key] and connects it to the screen. [onGoToDay]
 * receives the ISO date of the set behind a value, to open that day on the home screen.
 */
@Composable
fun StatisticsRoute(
    key: StatisticsKey,
    onGoToDay: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: StatisticsViewModel =
        hiltViewModel<StatisticsViewModel, StatisticsViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatisticsScreen(
        state = state,
        onBackClick = onBack,
        onPeriodChange = viewModel::onPeriodChange,
        onStartChange = viewModel::onStartChange,
        onEndChange = viewModel::onEndChange,
        onStatisticClick = viewModel::onStatisticClick,
        onPanelDismiss = viewModel::onPanelDismiss,
        onGoToDay = { date -> onGoToDay(date.toString()) },
    )
}
