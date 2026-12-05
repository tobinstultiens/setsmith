package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.ManageMeasurementsKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementEntryKey

/*
 * The entry points of the body tracker's screens: each collects its ViewModel's state and turns taps into ViewModel
 * calls or navigation keys.
 */

/**
 * The body tracker with its three tabs. The selected tab is saved, so it survives rotation; Back leaves the tracker
 * from any tab. The graph's "Open day" switches to the History tab, limited to that date.
 */
@Composable
fun BodyTrackerRoute(
    tracker: BodyTrackerViewModel,
    history: BodyHistoryViewModel,
    graph: MeasurementGraphViewModel,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    var tabIndex by rememberSaveable { mutableIntStateOf(BodyTab.Track.ordinal) }
    val trackState by tracker.uiState.collectAsStateWithLifecycle()
    val historyState by history.uiState.collectAsStateWithLifecycle()
    val graphState by graph.uiState.collectAsStateWithLifecycle()
    BodyTrackerScreen(
        state = BodyTrackerScreenState(trackState, historyState, graphState),
        tab = BodyTab.entries[tabIndex],
        actions =
            BodyTrackerActions(
                onBack = onBack,
                onManageClick = { onNavigate(ManageMeasurementsKey) },
                onTabChange = { tabIndex = it.ordinal },
                onMeasurementClick = { onNavigate(MeasurementEntryKey(it)) },
                history =
                    BodyHistoryActions(
                        onEntryClick = { measurementId, entryId ->
                            onNavigate(MeasurementEntryKey(measurementId, entryId))
                        },
                        onMeasurementChange = history::onMeasurementChange,
                        onShowAllDates = history::onShowAllDates,
                        onLoadMore = history::onLoadMore,
                    ),
                graph =
                    MeasurementGraphActions(
                        onMeasurementChange = graph::onMeasurementChange,
                        onSetGoal = graph::setGoal,
                        onRangeChange = graph::onRangeChange,
                        onStartChange = graph::onStartChange,
                        onEndChange = graph::onEndChange,
                        onOptionsChange = graph::onOptionsChange,
                        onPointSelect = graph::onPointSelect,
                        onPointStep = graph::onPointStep,
                        onShowDate = {
                            history.onShowDate(it)
                            tabIndex = BodyTab.History.ordinal
                        },
                    ),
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
                onClear = viewModel::clear,
                onDelete = viewModel::delete,
            ),
    )
}

@Composable
fun ManageMeasurementsRoute(
    viewModel: ManageMeasurementsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ManageMeasurementsScreen(
        state = state,
        actions =
            ManageMeasurementsActions(
                onBack = onBack,
                onReset = viewModel::reset,
                onEnabledChange = viewModel::setEnabled,
                onMove = viewModel::move,
                onAdd = viewModel::addMeasurement,
            ),
    )
}
