package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.navigation.OneRepMaxCalculatorKey

/** Entry point of the 1RM calculator: obtains the ViewModel for [key] and connects it to the screen. */
@Composable
fun OneRepMaxCalculatorRoute(
    key: OneRepMaxCalculatorKey,
    onBack: () -> Unit,
    viewModel: OneRepMaxCalculatorViewModel =
        hiltViewModel<OneRepMaxCalculatorViewModel, OneRepMaxCalculatorViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    OneRepMaxCalculatorScreen(
        state = state,
        onBackClick = onBack,
        onWeightChange = viewModel::onWeightChange,
        onRepsChange = viewModel::onRepsChange,
        onRoundingChange = viewModel::onRoundingChange,
        onRowClick = viewModel::onRowClick,
        onAddRepsChange = viewModel::onAddRepsChange,
        onAddClick = viewModel::onAddToWorkout,
        onAddedShown = viewModel::onAddedShown,
    )
}
