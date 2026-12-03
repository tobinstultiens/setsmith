package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import java.time.LocalDate

/**
 * The [SupersetRepository] the app gets: [supersets], plus a reschedule of the automatic backup (DAT-02) after every
 * write that changed something, like after any other change to the workout log (see
 * [BackupSchedulingWorkoutRepository]). A refused write changed nothing and schedules nothing, and neither does one
 * that throws.
 *
 * Reads (`observe...`) pass through unchanged; a test fails if a new write is not overridden here. Scheduling never
 * makes a change fail: the change is stored first, and a scheduling error is only logged.
 */
internal class BackupSchedulingSupersetRepository(
    private val supersets: SupersetRepository,
    private val scheduler: AutomaticBackupScheduler,
) : SupersetRepository by supersets {
    override suspend fun createSuperset(
        date: LocalDate,
        exerciseIds: List<Long>,
        settings: SupersetSettings,
    ): SupersetWriteResult = supersets.createSuperset(date, exerciseIds, settings).scheduled()

    override suspend fun addToSuperset(
        supersetId: Long,
        exerciseIds: List<Long>,
    ): SupersetWriteResult = supersets.addToSuperset(supersetId, exerciseIds).scheduled()

    override suspend fun updateSuperset(
        supersetId: Long,
        settings: SupersetSettings,
    ): SupersetWriteResult = supersets.updateSuperset(supersetId, settings).scheduled()

    override suspend fun removeFromSuperset(
        supersetId: Long,
        exerciseId: Long,
    ): SupersetWriteResult = supersets.removeFromSuperset(supersetId, exerciseId).scheduled()

    override suspend fun dissolveSuperset(supersetId: Long): SupersetWriteResult =
        supersets.dissolveSuperset(supersetId).scheduled()

    override suspend fun copySuperset(
        request: SupersetCopyRequest,
        rule: RecordRule,
    ): WorkoutCopyResult =
        supersets.copySuperset(request, rule).also {
            if (it is WorkoutCopyResult.Copied) scheduler.scheduleAfterChangeQuietly()
        }

    private suspend fun SupersetWriteResult.scheduled(): SupersetWriteResult =
        also { if (it is SupersetWriteResult.Done) scheduler.scheduleAfterChangeQuietly() }
}
