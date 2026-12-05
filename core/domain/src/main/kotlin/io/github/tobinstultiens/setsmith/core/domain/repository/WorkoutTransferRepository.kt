package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetTransfer
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Copying and moving a whole or partial day's workout to another date (LOG-08), and adding the sets of a routine day
 * by the same copy rules (RTN-03, [logRoutineDay]). Kept apart from [WorkoutRepository],
 * which is at the detekt limit of functions per interface; the app gets it wrapped so that every write schedules the
 * automatic backup like every other change to logged sets.
 *
 * Each write is one transaction that reads both days, checks them against what the user saw, writes, and rebuilds
 * the personal record marks of every exercise whose sets it added or moved with [RecordRule]: if anything fails,
 * nothing has changed, and there is no moment in which a mark is stale. The record stamp stays valid because the
 * marks are built by the same rule. All functions are main-safe.
 */
interface WorkoutTransferRepository {
    /** Every date on which at least one set is logged; emits again whenever that changes. */
    fun observeWorkoutDates(): Flow<Set<LocalDate>>

    /**
     * Adds copies of the picked sets of [WorkoutCopyRequest.source] to [WorkoutCopyRequest.target] as
     * [WorkoutTransfer.copies] makes them, if the source day still holds what the user saw
     * ([WorkoutTransfer.sourceIsUnchanged]); otherwise writes nothing and returns [WorkoutCopyResult.SourceChanged].
     * The caller has checked the picked values ([WorkoutCopyResult.InvalidValues] is never returned here).
     */
    suspend fun copySets(
        request: WorkoutCopyRequest,
        rule: RecordRule,
    ): WorkoutCopyResult

    /**
     * Copies every set of the latest workout before [target] ([WorkoutTransfer.previousWorkoutDate]) to [target],
     * as [copySets] would with every set ticked and unchanged. Choosing the day and copying are one transaction.
     * Returns [WorkoutCopyResult.NothingToCopy] when there is no earlier workout.
     */
    suspend fun copyPreviousWorkout(
        target: LocalDate,
        rule: RecordRule,
    ): WorkoutCopyResult

    /**
     * "Log all" of a routine day (RTN-03): adds the [RoutineLogRequest.sets] to [RoutineLogRequest.date] as
     * [WorkoutTransfer.logged] makes them against the day as it is in the transaction, and recreates the
     * [RoutineLogRequest.supersets] there by the copy rule ([SupersetTransfer.carried]). Sets of exercises that no
     * longer exist are left out. The caller has checked the values ([RoutineLogResult.MissingValues] is never returned
     * here); [RoutineLogResult.NothingToLog] when no set is left to add.
     */
    suspend fun logRoutineDay(
        request: RoutineLogRequest,
        rule: RecordRule,
    ): RoutineLogResult

    /**
     * Moves the workout of [WorkoutMovePlan.from] to [WorkoutMovePlan.to], except the sets [WorkoutMovePlan.kept]
     * (GAP-02), if both days still hold exactly what the user [confirmed] and [WorkoutMove.refusal] allows it. It
     * writes what `WorkoutMoveWrites.of` decides: every moved set keeps its id and everything but its date, set
     * order and exercise position, the sets that stay close ranks, and the supersets of both days follow the rule
     * for fewer than two exercises. The workout comment is moved or joined ([WorkoutMove.joinedComment]) and the
     * workout time moved only when the whole workout moves. Otherwise nothing is written.
     */
    suspend fun moveWorkout(
        confirmed: WorkoutMovePlan,
        rule: RecordRule,
    ): WorkoutMoveResult
}
