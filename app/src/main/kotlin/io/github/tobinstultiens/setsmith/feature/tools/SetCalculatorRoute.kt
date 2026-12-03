package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.navigation.SetCalculatorKey

/** Entry point of the set calculator: obtains the ViewModel for [key] and connects it to the screen. */
@Composable
fun SetCalculatorRoute(
    key: SetCalculatorKey,
    onBack: () -> Unit,
    viewModel: SetCalculatorViewModel =
        hiltViewModel<SetCalculatorViewModel, SetCalculatorViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SetCalculatorScreen(
        state = state,
        onBackClick = onBack,
        onMaximumChange = viewModel::onMaximumChange,
        onUseBestEstimate = viewModel::onUseBestEstimate,
        onUseHeaviest = viewModel::onUseHeaviest,
        onCustomPercentChange = viewModel::onCustomPercentChange,
        onRoundingChange = viewModel::onRoundingChange,
        onRowClick = viewModel::onRowClick,
        onAddRepsChange = viewModel::onAddRepsChange,
        onAddClick = viewModel::onAddToWorkout,
        onAddedShown = viewModel::onAddedShown,
    )
}
