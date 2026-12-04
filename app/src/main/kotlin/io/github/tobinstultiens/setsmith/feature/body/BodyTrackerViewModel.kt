package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEntries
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

/** [status] is where the latest value stands against the measurement's goal (BDY-02). */
data class TrackedMeasurementRow(
    val id: Long,
    val name: String,
    val unit: ShownUnit,
    val latest: EntryRow?,
    val status: GoalStatus = GoalStatus(),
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
                        tracked.map { row ->
                            val measurement = row.measurement
                            TrackedMeasurementRow(
                                id = measurement.id,
                                name = measurement.name,
                                unit = measurement.shownUnit(system),
                                latest = row.latestEntry?.toRow(measurement, system),
                                status =
                                    measurement.goalStatus(
                                        GoalEntries(row.firstEntry, row.previousEntry, row.latestEntry),
                                        system,
                                    ),
                            )
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BodyTrackerUiState())
    }
