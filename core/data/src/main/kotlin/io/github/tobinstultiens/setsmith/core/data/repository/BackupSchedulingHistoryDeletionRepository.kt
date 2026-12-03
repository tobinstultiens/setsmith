package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.repository.HistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule

/**
 * The [HistoryDeletionRepository] the app gets: [deletions], plus a reschedule of the automatic backup (DAT-02)
 * after a bulk delete of workout history, like after any other change to logged sets (see
 * [BackupSchedulingWorkoutRepository]). The next automatic backup therefore holds the history as it is after the
 * delete; older automatic backups rotate out only as newer ones are written, and manual backups are never touched.
 *
 * Reads (`observe...`) pass through unchanged; a test fails if a new write is not overridden here. A delete that
 * removed nothing (the counts had changed) schedules nothing, and neither does one that throws.
 */
internal class BackupSchedulingHistoryDeletionRepository(
    private val deletions: HistoryDeletionRepository,
    private val scheduler: AutomaticBackupScheduler,
) : HistoryDeletionRepository by deletions {
    override suspend fun deleteIfCountsAre(
        scope: HistoryScope,
        confirmed: HistoryCounts,
        rule: RecordRule,
    ): HistoryDeletion =
        deletions.deleteIfCountsAre(scope, confirmed, rule).also { result ->
            if (result is HistoryDeletion.Deleted && !result.removed.isEmpty) scheduler.scheduleAfterChangeQuietly()
        }
}
