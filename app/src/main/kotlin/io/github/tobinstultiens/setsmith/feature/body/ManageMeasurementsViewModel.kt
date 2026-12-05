package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementRules
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/** Every measurement, enabled or not, in the user's order. */
data class ManageMeasurementsUiState(
    val isLoading: Boolean = true,
    val measurements: List<ManagedMeasurementRow> = emptyList(),
)

data class ManagedMeasurementRow(
    val id: Long,
    val name: String,
    val unit: ShownUnit,
    val isEnabled: Boolean,
    val canMoveUp: Boolean,
    val canMoveDown: Boolean,
)

@HiltViewModel
class ManageMeasurementsViewModel
    @Inject
    constructor(
        private val repository: MeasurementRepository,
        settings: SettingsRepository,
    ) : ViewModel() {
        /** Moves run one after the other, each on the stored order, so quick taps are never lost. */
        private val reordering = Mutex()

        val uiState: StateFlow<ManageMeasurementsUiState> =
            combine(repository.observeMeasurements(), settings.unitSystem) { measurements, system ->
                ManageMeasurementsUiState(
                    isLoading = false,
                    measurements =
                        measurements.mapIndexed { index, measurement ->
                            ManagedMeasurementRow(
                                id = measurement.id,
                                name = measurement.name,
                                unit = measurement.shownUnit(system),
                                isEnabled = measurement.isEnabled,
                                canMoveUp = index > 0,
                                canMoveDown = index < measurements.lastIndex,
                            )
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ManageMeasurementsUiState())

        fun setEnabled(
            id: Long,
            enabled: Boolean,
        ) {
            viewModelScope.launch { repository.setMeasurementEnabled(id, enabled) }
        }

        /** Moves the measurement [by] places: negative is up, positive is down. */
        fun move(
            id: Long,
            by: Int,
        ) {
            viewModelScope.launch {
                reordering.withLock {
                    val order = repository.observeMeasurements().first().map { it.id }
                    val moved = MeasurementRules.move(order, id, by)
                    if (moved != order) repository.reorderMeasurements(moved)
                }
            }
        }

        /** Deletes every entry of the measurement (its goal and its place in the list stay). The screen asks first. */
        fun reset(id: Long) {
            viewModelScope.launch { repository.resetMeasurement(id) }
        }

        /** Adds a measurement at the end of the list. Ignored when the name or unit is not valid. */
        fun addMeasurement(
            name: String,
            unit: MeasurementUnit,
            customUnit: String,
        ) {
            if (!MeasurementRules.isValidNewMeasurement(name, unit, customUnit)) return
            viewModelScope.launch { repository.addMeasurement(name.trim(), unit, customUnit.trim()) }
        }
    }
