package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.ManageMeasurementsKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementEntryKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementGraphKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementHistoryKey

/*
 * The entry points of the body tracker's screens: each collects its ViewModel's state and turns
 * taps into ViewModel calls or navigation keys.
 */

@Composable
fun BodyTrackerRoute(
    viewModel: BodyTrackerViewModel,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BodyTrackerScreen(
        state = state,
        onBack = onBack,
        onMeasurementClick = { onNavigate(MeasurementHistoryKey(it)) },
        onManageClick = { onNavigate(ManageMeasurementsKey) },
    )
}

@Composable
fun MeasurementHistoryRoute(
    key: MeasurementHistoryKey,
    viewModel: MeasurementHistoryViewModel,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MeasurementHistoryScreen(
        state = state,
        actions =
            MeasurementHistoryActions(
                onBack = onBack,
                onAddEntry = { onNavigate(MeasurementEntryKey(key.measurementId)) },
                onEntryClick = { onNavigate(MeasurementEntryKey(key.measurementId, it)) },
                onReset = viewModel::reset,
                onGraph = { onNavigate(MeasurementGraphKey(key.measurementId)) },
                onSetGoal = viewModel::setGoal,
            ),
    )
}

@Composable
fun MeasurementGraphRoute(
    viewModel: MeasurementGraphViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MeasurementGraphScreen(
        state = state,
        actions =
            MeasurementGraphActions(
                onBack = onBack,
                onRangeChange = viewModel::onRangeChange,
                onStartChange = viewModel::onStartChange,
                onEndChange = viewModel::onEndChange,
                onOptionsChange = viewModel::onOptionsChange,
                onPointSelect = viewModel::onPointSelect,
            ),
    )
}

@Composable
fun EntryEditorRoute(
    viewModel: EntryEditorViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isFinished) {
        if (state.isFinished) onBack()
    }
    EntryEditorScreen(
        state = state,
        actions =
            EntryEditorActions(
                onBack = onBack,
                onValueChange = viewModel::onValueChange,
                onDateChange = viewModel::onDateChange,
                onTimeChange = viewModel::onTimeChange,
                onCommentChange = viewModel::onCommentChange,
                onSave = viewModel::save,
                onDelete = viewModel::delete,
            ),
    )
}

@Composable
fun ManageMeasurementsRoute(
    viewModel: ManageMeasurementsViewModel,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ManageMeasurementsScreen(
        state = state,
        actions =
            ManageMeasurementsActions(
                onBack = onBack,
                onMeasurementClick = { onNavigate(MeasurementHistoryKey(it)) },
                onEnabledChange = viewModel::setEnabled,
                onMove = viewModel::move,
                onAdd = viewModel::addMeasurement,
            ),
    )
}
