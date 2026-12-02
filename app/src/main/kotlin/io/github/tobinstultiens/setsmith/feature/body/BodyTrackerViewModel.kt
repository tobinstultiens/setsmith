package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** What the body tracker shows: the enabled measurements in order, each with its latest value. */
data class BodyTrackerUiState(
    val isLoading: Boolean = true,
    val measurements: List<TrackedMeasurementRow> = emptyList(),
)

data class TrackedMeasurementRow(
    val id: Long,
    val name: String,
    val unit: ShownUnit,
    val latest: EntryRow?,
)

@HiltViewModel
class BodyTrackerViewModel
    @Inject
    constructor(
        repository: MeasurementRepository,
        settings: SettingsRepository,
    ) : ViewModel() {
        val uiState: StateFlow<BodyTrackerUiState> =
            combine(repository.observeTrackedMeasurements(), settings.unitSystem) { tracked, system ->
                BodyTrackerUiState(
                    isLoading = false,
                    measurements =
                        tracked.map { (measurement, latest) ->
                            TrackedMeasurementRow(
                                id = measurement.id,
                                name = measurement.name,
                                unit = measurement.shownUnit(system),
                                latest = latest?.toRow(measurement, system),
                            )
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BodyTrackerUiState())
    }
