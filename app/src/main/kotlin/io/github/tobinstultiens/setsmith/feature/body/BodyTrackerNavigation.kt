package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.BodyTrackerKey
import io.github.tobinstultiens.setsmith.navigation.ManageMeasurementsKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementEntryKey

/** How the body tracker's entries obtain their ViewModels: from Hilt in the app, built from fakes in tests. */
interface BodyTrackerViewModels {
    @Composable
    fun tracker(): BodyTrackerViewModel

    @Composable
    fun history(): BodyHistoryViewModel

    @Composable
    fun graph(): MeasurementGraphViewModel

    @Composable
    fun entryEditor(key: MeasurementEntryKey): EntryEditorViewModel

    @Composable
    fun manage(): ManageMeasurementsViewModel
}

/** The app's ViewModels, scoped to their navigation entry. */
object HiltBodyTrackerViewModels : BodyTrackerViewModels {
    @Composable
    override fun tracker(): BodyTrackerViewModel = hiltViewModel()

    @Composable
    override fun history(): BodyHistoryViewModel = hiltViewModel()

    @Composable
    override fun graph(): MeasurementGraphViewModel = hiltViewModel()

    @Composable
    override fun entryEditor(key: MeasurementEntryKey): EntryEditorViewModel =
        hiltViewModel<EntryEditorViewModel, EntryEditorViewModel.Factory> { it.create(key) }

    @Composable
    override fun manage(): ManageMeasurementsViewModel = hiltViewModel()
}

/**
 * The body tracker's destinations: the tracker with its three tabs (the screen the navigation drawer opens), the entry
 * form and the list of measurements to manage.
 */
fun EntryProviderScope<NavKey>.bodyTrackerEntries(
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    viewModels: BodyTrackerViewModels = HiltBodyTrackerViewModels,
) {
    entry<BodyTrackerKey> {
        BodyTrackerRoute(viewModels.tracker(), viewModels.history(), viewModels.graph(), onNavigate, onBack)
    }
    entry<MeasurementEntryKey> { key -> EntryEditorRoute(viewModels.entryEditor(key), onBack) }
    entry<ManageMeasurementsKey> { ManageMeasurementsRoute(viewModels.manage(), onBack) }
}
