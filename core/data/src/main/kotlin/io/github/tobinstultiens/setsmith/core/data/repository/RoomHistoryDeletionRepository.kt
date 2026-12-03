package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.HistoryCountsRow
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutSetDao
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryCoverage
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.repository.HistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Bulk delete of workout history (DAT-04). What a scope covers comes from [HistoryCoverage] in the domain; this
 * class only hands its filters to the queries of [WorkoutSetDao]. The delete counts, deletes and rebuilds the
 * record marks in one write transaction; the record stamp (`application_id`) is not touched, and the marks stay
 * built by the same rule, so it stays valid.
 */
internal class RoomHistoryDeletionRepository
    @Inject
    constructor(
        private val dao: WorkoutSetDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : HistoryDeletionRepository {
        override fun observeCounts(scope: HistoryScope): Flow<HistoryCounts> {
            val coverage = HistoryCoverage.of(scope)
            return dao
                .observeHistoryCounts(coverage.from, coverage.to, coverage.exerciseId, coverage.includesWorkoutComments)
                .map { it.toDomain() }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)
        }

        override suspend fun deleteIfCountsAre(
            scope: HistoryScope,
            confirmed: HistoryCounts,
            rule: RecordRule,
        ): HistoryDeletion =
            withContext(ioDispatcher) {
                val coverage = HistoryCoverage.of(scope)
                val current =
                    dao
                        .deleteHistoryIfCountsAre(
                            from = coverage.from,
                            to = coverage.to,
                            exerciseId = coverage.exerciseId,
                            comments = coverage.includesWorkoutComments,
                            confirmed = confirmed.toRow(),
                            rule = rule,
                        ).toDomain()
                if (current == confirmed) HistoryDeletion.Deleted(current) else HistoryDeletion.Changed(current)
            }
    }

private fun HistoryCountsRow.toDomain() =
    HistoryCounts(
        sets = sets,
        setsWithComments = setsWithComments,
        emptiedDays = emptiedDays,
        workoutComments = workoutComments,
        workoutTimes = workoutTimes,
    )

private fun HistoryCounts.toRow() =
    HistoryCountsRow(
        sets = sets,
        setsWithComments = setsWithComments,
        emptiedDays = emptiedDays,
        workoutComments = workoutComments,
        workoutTimes = workoutTimes,
    )
