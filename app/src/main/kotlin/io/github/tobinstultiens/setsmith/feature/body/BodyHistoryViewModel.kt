package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementChanges
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementConversion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryEntry
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryFilter
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.navigation.BodyHistoryKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalDateTime

/** A measurement the filter of the combined history offers; [isEnabled] false when it is hidden in the body tracker. */
data class HistoryFilterOption(
    val id: Long,
    val name: String,
    val isEnabled: Boolean,
)

/** One entry of the combined history: [value] in the shown [unit], with its [change] from the measurement's previous entry. */
data class HistoryRow(
    val entryId: Long,
    val measurementId: Long,
    val name: String,
    val unit: ShownUnit,
    val value: Double,
    val dateTime: LocalDateTime,
    val comment: String,
    val change: EntryChange?,
)

/** The entries of one date, in the measurements' own order. */
data class HistoryDay(
    val date: LocalDate,
    val rows: List<HistoryRow>,
)

/**
 * The combined history of the body tracker (issue 97): [days] newest first, narrowed by [selectedMeasurementId] (null:
 * all) and [date] (null: all dates). [filters] are the measurements that are enabled or have entries, in their order.
 * [hasMore] is true while more entries exist than were loaded; the screen asks for them as the end of the list comes
 * into view.
 */
data class BodyHistoryUiState(
    val isLoading: Boolean = true,
    val filters: List<HistoryFilterOption> = emptyList(),
    val selectedMeasurementId: Long? = null,
    val date: LocalDate? = null,
    val days: List<HistoryDay> = emptyList(),
    val hasMore: Boolean = false,
)

/**
 * Drives the combined history. The chosen measurement and date are kept in the [SavedStateHandle], so they survive
 * rotation and the app being killed; a date from the [BodyHistoryKey] is only the starting value. The entries come from
 * [MeasurementHistoryRepository], which orders, filters and limits in the database; only [PAGE_SIZE] more are asked for
 * each time the end of the list is reached, so a long history is never loaded or joined as a whole. Entries of
 * disabled measurements are included, as they are still the user's data (and the filter offers them, marked hidden).
 */
@HiltViewModel(assistedFactory = BodyHistoryViewModel.Factory::class)
class BodyHistoryViewModel
    @AssistedInject
    constructor(
        @Assisted key: BodyHistoryKey,
        measurements: MeasurementRepository,
        history: MeasurementHistoryRepository,
        settings: SettingsRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: BodyHistoryKey): BodyHistoryViewModel
        }

        private val measurementId = savedState.getStateFlow<Long?>(KEY_MEASUREMENT, null)
        private val date =
            savedState.getStateFlow<String?>(KEY_DATE, key.epochDay?.let { LocalDate.ofEpochDay(it).toString() })
        private val limit = MutableStateFlow(PAGE_SIZE)

        private data class Query(
            val measurementId: Long?,
            val date: LocalDate?,
            val limit: Int,
        )

        private data class Loaded(
            val entries: List<HistoryEntry>,
            val measurements: List<Measurement>,
            val withEntries: Set<Long>,
            val system: UnitSystem,
        )

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<BodyHistoryUiState> =
            combine(measurementId, date, limit) { id, date, limit -> Query(id, date?.let(LocalDate::parse), limit) }
                .flatMapLatest { query ->
                    combine(
                        history.observeHistory(HistoryFilter(query.measurementId, query.date), query.limit),
                        measurements.observeMeasurements(),
                        history.observeMeasurementIdsWithEntries(),
                        settings.unitSystem,
                    ) { entries, all, withEntries, system ->
                        stateFor(
                            query,
                            Loaded(entries, all, withEntries, system),
                        )
                    }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BodyHistoryUiState())

        private fun stateFor(
            query: Query,
            loaded: Loaded,
        ): BodyHistoryUiState {
            val byId = loaded.measurements.associateBy { it.id }
            val rows =
                loaded.entries.mapNotNull { item ->
                    byId[item.entry.measurementId]?.let { toRow(item, it, loaded.system) }
                }
            return BodyHistoryUiState(
                isLoading = false,
                filters =
                    loaded.measurements
                        .filter { it.isEnabled || it.id in loaded.withEntries || it.id == query.measurementId }
                        .map { HistoryFilterOption(it.id, it.name, it.isEnabled) },
                selectedMeasurementId = query.measurementId,
                date = query.date,
                days = rows.groupBy { it.dateTime.toLocalDate() }.map { (date, day) -> HistoryDay(date, day) },
                hasMore = loaded.entries.size >= query.limit,
            )
        }

        private fun toRow(
            item: HistoryEntry,
            measurement: Measurement,
            system: UnitSystem,
        ) = HistoryRow(
            entryId = item.entry.id,
            measurementId = measurement.id,
            name = measurement.name,
            unit = measurement.shownUnit(system),
            value = MeasurementConversion.toShown(item.entry.value, measurement.unit, system),
            dateTime = item.entry.dateTime,
            comment = item.entry.comment,
            change =
                MeasurementChanges.between(
                    item.previousValue,
                    item.entry.value,
                    measurement.goal,
                    measurement.unit,
                    system,
                ),
        )

        /** Narrows the list to one measurement, or to all of them with null; the list starts from its top again. */
        fun onMeasurementChange(id: Long?) {
            savedState[KEY_MEASUREMENT] = id
            limit.value = PAGE_SIZE
        }

        /** Lists all dates again after the list was limited to one. */
        fun onShowAllDates() {
            savedState[KEY_DATE] = null
            limit.value = PAGE_SIZE
        }

        /** The end of the list came into view: asks for the next page, if the last one was full. */
        fun onLoadMore() {
            if (uiState.value.hasMore) limit.value += PAGE_SIZE
        }

        companion object {
            /** Entries asked for at a time. */
            const val PAGE_SIZE = 100
            private const val STOP_TIMEOUT_MILLIS = 5_000L
            private const val KEY_MEASUREMENT = "historyMeasurement"
            private const val KEY_DATE = "historyDate"
        }
    }
