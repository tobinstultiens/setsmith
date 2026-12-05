package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryAge
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryAgeRules
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEntries
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementChanges
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** What the Track tab shows: the enabled measurements in order, each with its latest value and its change. */
data class BodyTrackerUiState(
    val isLoading: Boolean = true,
    val measurements: List<TrackedMeasurementRow> = emptyList(),
)

/**
 * One row of the Track tab: the [latest] entry in the shown unit, how long ago it was ([age]) and its [change] from the
 * entry before it, with its effect on the measurement's goal. Both are null without an entry, and [change] is null with
 * only one.
 */
data class TrackedMeasurementRow(
    val id: Long,
    val name: String,
    val unit: ShownUnit,
    val latest: EntryRow?,
    val age: EntryAge? = null,
    val change: EntryChange? = null,
)

@HiltViewModel
class BodyTrackerViewModel
    @Inject
    constructor(
        repository: MeasurementRepository,
        settings: SettingsRepository,
        currentDate: CurrentDate,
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
                                age =
                                    row.latestEntry?.let {
                                        EntryAgeRules.of(it.dateTime.toLocalDate(), currentDate())
                                    },
                                change =
                                    MeasurementChanges.latest(
                                        GoalEntries(row.firstEntry, row.previousEntry, row.latestEntry),
                                        measurement.goal,
                                        measurement.unit,
                                        system,
                                    ),
                            )
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BodyTrackerUiState())
    }
