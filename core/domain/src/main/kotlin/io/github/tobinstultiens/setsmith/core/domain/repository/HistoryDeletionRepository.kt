package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryCoverage
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import kotlinx.coroutines.flow.Flow

/**
 * Counts and deletes workout history in bulk (DAT-04): logged sets and workout comments, as [HistoryCoverage] says
 * for each [HistoryScope], and nothing else. All functions are main-safe.
 */
interface HistoryDeletionRepository {
    /** What deleting [scope] would remove now; all four numbers describe one moment. Emits again when they change. */
    fun observeCounts(scope: HistoryScope): Flow<HistoryCounts>

    /**
     * Deletes [scope] if it still holds exactly [confirmed], and rebuilds the personal record marks of the exercises
     * that lost sets with [rule]. Counting, deleting and rebuilding are one write transaction: if anything fails,
     * nothing has changed, and the rows removed are the rows counted.
     *
     * @return [HistoryDeletion.Deleted] with what was removed, or [HistoryDeletion.Changed] with what [scope] holds
     * now if that is not [confirmed]; then nothing was deleted.
     */
    suspend fun deleteIfCountsAre(
        scope: HistoryScope,
        confirmed: HistoryCounts,
        rule: RecordRule,
    ): HistoryDeletion
}
