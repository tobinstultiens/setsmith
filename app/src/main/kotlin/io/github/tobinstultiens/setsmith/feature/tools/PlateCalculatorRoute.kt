package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.PlateCalculatorKey
import io.github.tobinstultiens.setsmith.navigation.PlatesKey

/**
 * Entry point of the plate calculator: obtains the ViewModel for [key] and connects it to the screen; "Plates" opens
 * the plate list on the unit the calculator uses.
 */
@Composable
fun PlateCalculatorRoute(
    key: PlateCalculatorKey,
    onBack: () -> Unit,
    onNavigate: (NavKey) -> Unit,
    viewModel: PlateCalculatorViewModel =
        hiltViewModel<PlateCalculatorViewModel, PlateCalculatorViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PlateCalculatorScreen(
        state = state,
        onBackClick = onBack,
        onTargetChange = viewModel::onTargetChange,
        onBarChange = viewModel::onBarChange,
        onUseBarForExercise = viewModel::onUseBarForExercise,
        onUseDefaultBar = viewModel::onUseDefaultBar,
        onPlatesClick = { onNavigate(PlatesKey(state.unitSystem)) },
    )
}
