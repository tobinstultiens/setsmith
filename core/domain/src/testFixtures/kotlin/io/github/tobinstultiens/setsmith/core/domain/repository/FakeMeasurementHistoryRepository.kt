package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEntries
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryEntry
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryFilter
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** In-memory [MeasurementHistoryRepository] over the data of a [FakeMeasurementRepository], with the real ordering. */
class FakeMeasurementHistoryRepository(
    private val source: FakeMeasurementRepository,
) : MeasurementHistoryRepository {
    /** The limits [observeHistory] was asked for, to test that a list loads in pages. */
    val requestedLimits = mutableListOf<Int>()

    override fun observeHistory(
        filter: HistoryFilter,
        limit: Int,
    ): Flow<List<HistoryEntry>> {
        requestedLimits += limit
        return combine(source.observeAllEntries(), source.observeMeasurements()) { entries, measurements ->
            val order = measurements.withIndex().associate { (index, measurement) -> measurement.id to index }
            entries
                .filter { filter.measurementId == null || it.measurementId == filter.measurementId }
                .filter { filter.date == null || it.dateTime.toLocalDate() == filter.date }
                .sortedWith(
                    compareByDescending<MeasurementEntry> { it.dateTime.toLocalDate() }
                        .thenBy { order[it.measurementId] ?: Int.MAX_VALUE }
                        .thenByDescending { it.dateTime }
                        .thenByDescending { it.id },
                ).take(limit)
                .map { HistoryEntry(it, previousValue(entries, it)) }
        }
    }

    private fun previousValue(
        all: List<MeasurementEntry>,
        entry: MeasurementEntry,
    ): Double? =
        all
            .filter { it.measurementId == entry.measurementId }
            .sortedWith(GoalEntries.oldestFirst)
            .takeWhile { it.id != entry.id }
            .lastOrNull()
            ?.value

    override fun observeMeasurementIdsWithEntries(): Flow<Set<Long>> =
        source.observeAllEntries().map { all -> all.map { it.measurementId }.toSet() }
}
