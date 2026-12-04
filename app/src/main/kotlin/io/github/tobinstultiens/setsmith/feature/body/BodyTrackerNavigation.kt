package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.BodyHistoryKey
import io.github.tobinstultiens.setsmith.navigation.BodyTrackerKey
import io.github.tobinstultiens.setsmith.navigation.ManageMeasurementsKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementEntryKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementGraphKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementHistoryKey

/** How the body tracker's entries obtain their ViewModels: from Hilt in the app, built from fakes in tests. */
interface BodyTrackerViewModels {
    @Composable
    fun tracker(): BodyTrackerViewModel

    @Composable
    fun history(key: MeasurementHistoryKey): MeasurementHistoryViewModel

    @Composable
    fun entryEditor(key: MeasurementEntryKey): EntryEditorViewModel

    @Composable
    fun manage(): ManageMeasurementsViewModel

    @Composable
    fun graph(key: MeasurementGraphKey): MeasurementGraphViewModel

    @Composable
    fun combinedHistory(key: BodyHistoryKey): BodyHistoryViewModel
}

/** The app's ViewModels, scoped to their navigation entry. */
object HiltBodyTrackerViewModels : BodyTrackerViewModels {
    @Composable
    override fun tracker(): BodyTrackerViewModel = hiltViewModel()

    @Composable
    override fun history(key: MeasurementHistoryKey): MeasurementHistoryViewModel =
        hiltViewModel<MeasurementHistoryViewModel, MeasurementHistoryViewModel.Factory> { it.create(key.measurementId) }

    @Composable
    override fun entryEditor(key: MeasurementEntryKey): EntryEditorViewModel =
        hiltViewModel<EntryEditorViewModel, EntryEditorViewModel.Factory> { it.create(key) }

    @Composable
    override fun manage(): ManageMeasurementsViewModel = hiltViewModel()

    @Composable
    override fun graph(key: MeasurementGraphKey): MeasurementGraphViewModel =
        hiltViewModel<MeasurementGraphViewModel, MeasurementGraphViewModel.Factory> { it.create(key.measurementId) }

    @Composable
    override fun combinedHistory(key: BodyHistoryKey): BodyHistoryViewModel =
        hiltViewModel<BodyHistoryViewModel, BodyHistoryViewModel.Factory> { it.create(key) }
}

/** The body tracker's destinations: the tracker the home menu opens, and the screens below it (with the graph, BDY-02). */
fun EntryProviderScope<NavKey>.bodyTrackerEntries(
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    viewModels: BodyTrackerViewModels = HiltBodyTrackerViewModels,
) {
    entry<BodyTrackerKey> { BodyTrackerRoute(viewModels.tracker(), onNavigate, onBack) }
    entry<MeasurementHistoryKey> { key -> MeasurementHistoryRoute(key, viewModels.history(key), onNavigate, onBack) }
    entry<MeasurementEntryKey> { key -> EntryEditorRoute(viewModels.entryEditor(key), onBack) }
    entry<ManageMeasurementsKey> { ManageMeasurementsRoute(viewModels.manage(), onNavigate, onBack) }
    entry<MeasurementGraphKey> { key -> MeasurementGraphRoute(viewModels.graph(key), onNavigate, onBack) }
    entry<BodyHistoryKey> { key -> BodyHistoryRoute(viewModels.combinedHistory(key), onNavigate, onBack) }
}
