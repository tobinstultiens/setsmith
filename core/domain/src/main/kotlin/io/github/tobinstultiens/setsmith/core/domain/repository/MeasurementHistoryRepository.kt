package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.HistoryEntry
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryFilter
import kotlinx.coroutines.flow.Flow

/**
 * The read side of the body tracker's combined history (issue 97), apart from [MeasurementRepository] to keep both
 * small. Reads emit again whenever the data changes. All functions are main-safe.
 */
interface MeasurementHistoryRepository {
    /**
     * The entries of all measurements, enabled or not, that match [filter], at most [limit] of them: by date, newest
     * date first; within a date in the measurements' own order (position, then id); within one measurement on a date
     * newest first (latest time, then the one added last). Each carries the value of the entry before it, so a screen
     * needs no second read. The database does the ordering, limiting and joining.
     */
    fun observeHistory(
        filter: HistoryFilter,
        limit: Int,
    ): Flow<List<HistoryEntry>>

    /** The ids of the measurements that have at least one entry. */
    fun observeMeasurementIdsWithEntries(): Flow<Set<Long>>
}
