package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.Converters
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementEntryDao
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryEntry
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryFilter
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementHistoryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * The combined history of the body tracker. Only reads, so unlike [BackupSchedulingMeasurementRepository] nothing wraps
 * it.
 */
internal class RoomMeasurementHistoryRepository
    @Inject
    constructor(
        private val entryDao: MeasurementEntryDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : MeasurementHistoryRepository {
        override fun observeHistory(
            filter: HistoryFilter,
            limit: Int,
        ): Flow<List<HistoryEntry>> =
            entryDao
                .observeHistory(
                    measurementId = filter.measurementId,
                    from = filter.date?.atStartOfDay()?.let(::text),
                    until =
                        filter.date
                            ?.plusDays(1)
                            ?.atStartOfDay()
                            ?.let(::text),
                    limit = limit,
                ).map { rows -> rows.map { HistoryEntry(it.entry.toDomain(), it.previousValue) } }
                .flowOn(ioDispatcher)

        override fun observeMeasurementIdsWithEntries(): Flow<Set<Long>> =
            entryDao
                .observeMeasurementIdsWithEntries()
                .map { it.toSet() }
                .flowOn(ioDispatcher)

        private fun text(dateTime: LocalDateTime): String = Converters.localDateTimeToText(dateTime)
    }
