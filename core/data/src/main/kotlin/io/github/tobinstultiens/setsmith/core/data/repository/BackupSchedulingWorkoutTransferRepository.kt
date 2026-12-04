package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
import java.time.LocalDate

/**
 * The [WorkoutTransferRepository] the app gets: [transfers], plus a reschedule of the automatic backup (DAT-02)
 * after a copy, a move or a routine day's "Log all" (RTN-03) that wrote something, like after any other change to logged sets (see
 * [BackupSchedulingWorkoutRepository]). A write that was refused (the days changed, nothing to copy) changed
 * nothing and schedules nothing, and neither does one that throws.
 *
 * Reads (`observe...`) pass through unchanged; a test fails if a new write is not overridden here. Scheduling never
 * makes a change fail: the change is stored first, and a scheduling error is only logged.
 */
internal class BackupSchedulingWorkoutTransferRepository(
    private val transfers: WorkoutTransferRepository,
    private val scheduler: AutomaticBackupScheduler,
) : WorkoutTransferRepository by transfers {
    override suspend fun copySets(
        request: WorkoutCopyRequest,
        rule: RecordRule,
    ): WorkoutCopyResult = transfers.copySets(request, rule).also { if (it is WorkoutCopyResult.Copied) changed() }

    override suspend fun copyPreviousWorkout(
        target: LocalDate,
        rule: RecordRule,
    ): WorkoutCopyResult =
        transfers.copyPreviousWorkout(target, rule).also { if (it is WorkoutCopyResult.Copied) changed() }

    override suspend fun logRoutineDay(
        request: RoutineLogRequest,
        rule: RecordRule,
    ): RoutineLogResult = transfers.logRoutineDay(request, rule).also { if (it is RoutineLogResult.Logged) changed() }

    override suspend fun moveWorkout(
        confirmed: WorkoutMovePlan,
        rule: RecordRule,
    ): WorkoutMoveResult = transfers.moveWorkout(confirmed, rule).also { if (it is WorkoutMoveResult.Moved) changed() }

    private suspend fun changed() = scheduler.scheduleAfterChangeQuietly()
}
