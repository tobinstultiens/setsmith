package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One measurement's history, newest first. [name] is empty while loading or if the measurement is gone. */
data class MeasurementHistoryUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val unit: ShownUnit? = null,
    val entries: List<EntryRow> = emptyList(),
)

@HiltViewModel(assistedFactory = MeasurementHistoryViewModel.Factory::class)
class MeasurementHistoryViewModel
    @AssistedInject
    constructor(
        @Assisted private val measurementId: Long,
        private val repository: MeasurementRepository,
        settings: SettingsRepository,
    ) : ViewModel() {
        val uiState: StateFlow<MeasurementHistoryUiState> =
            combine(
                repository.observeMeasurements().map { all -> all.firstOrNull { it.id == measurementId } },
                repository.observeEntries(measurementId),
                settings.unitSystem,
            ) { measurement, entries, system ->
                if (measurement == null) {
                    MeasurementHistoryUiState(isLoading = false)
                } else {
                    MeasurementHistoryUiState(
                        isLoading = false,
                        name = measurement.name,
                        unit = measurement.shownUnit(system),
                        entries = entries.map { it.toRow(measurement, system) },
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeasurementHistoryUiState())

        /** Deletes every entry of the measurement. The screen asks for confirmation first. */
        fun reset() {
            viewModelScope.launch { repository.resetMeasurement(measurementId) }
        }

        @AssistedFactory
        interface Factory {
            fun create(measurementId: Long): MeasurementHistoryViewModel
        }
    }
