package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.navigation.PlatesKey

/** Entry point of the plate list: obtains the ViewModel for [key] and connects it to the screen. */
@Composable
fun PlatesRoute(
    key: PlatesKey,
    onBack: () -> Unit,
    viewModel: PlatesViewModel =
        hiltViewModel<PlatesViewModel, PlatesViewModel.Factory>(creationCallback = { it.create(key) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PlatesScreen(state = state, onBackClick = onBack, actions = platesActions(viewModel))
}

/** The screen's callbacks wired to [viewModel]. */
internal fun platesActions(viewModel: PlatesViewModel) =
    PlatesActions(
        onUnitChange = viewModel::onUnitChange,
        onEnabledChange = viewModel::onEnabledChange,
        onEditClick = viewModel::onEditClick,
        onAddClick = viewModel::onAddClick,
        onRestoreClick = viewModel::onRestoreClick,
        onRestoreConfirm = viewModel::onRestoreConfirm,
        onRestoreDismiss = viewModel::onRestoreDismiss,
        editor =
            PlateEditorActions(
                onWeightChange = viewModel::onWeightChange,
                onQuantityChange = viewModel::onQuantityChange,
                onColorChange = viewModel::onColorChange,
                onSave = viewModel::onEditorSave,
                onDelete = viewModel::onEditorDelete,
                onDismiss = viewModel::onEditorDismiss,
            ),
    )
