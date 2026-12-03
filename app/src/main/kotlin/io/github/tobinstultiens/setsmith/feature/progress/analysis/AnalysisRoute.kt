package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Entry point of the analysis screen: obtains the ViewModel and connects it to the screen. */
@Composable
fun AnalysisRoute(
    onBack: () -> Unit,
    viewModel: AnalysisViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AnalysisScreen(
        state = state,
        actions =
            AnalysisActions(
                onBack = onBack,
                onUp = viewModel::onUp,
                onViewChange = viewModel::onViewChange,
                onPeriodChange = viewModel::onPeriodChange,
                onStep = viewModel::onStep,
                onStartChange = viewModel::onStartChange,
                onEndChange = viewModel::onEndChange,
                onMetricChange = viewModel::onMetricChange,
                onCategoryOpen = viewModel::onCategoryOpen,
                onChildOpen = viewModel::onChildOpen,
                onYearlyMetricChange = viewModel::onYearlyMetricChange,
                onYearToggle = viewModel::onYearToggle,
                onYearlyCategoryChange = viewModel::onYearlyCategoryChange,
                onYearlyExerciseChange = viewModel::onYearlyExerciseChange,
                onRangeChange = viewModel::onRangeChange,
                onDurationStartChange = viewModel::onDurationStartChange,
                onDurationEndChange = viewModel::onDurationEndChange,
                onPointSelect = viewModel::onPointSelect,
            ),
    )
}
