package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * "Move workout" (LOG-08): moves all sets and the workout comment of one day to another ([WorkoutMove]), or only the
 * sets the user left ticked in the review (GAP-02), when the others are `kept`. [plan] says what the move involves,
 * so the screen can ask first when the target day already has a workout or a comment; the move itself checks in its
 * transaction that both days still hold what the user confirmed, writes what `WorkoutMoveWrites` decides, and
 * rebuilds the record marks of the moved exercises, whose dates decide ties. The supersets of the day move with it
 * (LOG-11, `SupersetTransfer`); a superset changed on either day meanwhile counts as a change like a set does. So
 * does its workout time (LOG-10, `WorkoutTimeRules.afterMove`).
 */
class MoveWorkoutUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val transfers: WorkoutTransferRepository,
        private val supersets: SupersetRepository,
        private val times: WorkoutTimeRepository,
    ) {
        private val rule = RecordRule(PersonalRecords::recordSetIds)

        /**
         * What moving the workout of [from] to [to] involves now, when the sets [kept] (the ones the user unticked)
         * stay on [from]; with none kept, the whole workout.
         */
        suspend fun plan(
            from: LocalDate,
            to: LocalDate,
            kept: Set<Long> = emptySet(),
        ): WorkoutMovePlan =
            WorkoutMove.plan(
                from = from,
                to = to,
                fromSets = workouts.observeSetsOn(from).first(),
                fromComment = workouts.observeWorkoutComment(from).first()?.text,
                toSets = workouts.observeSetsOn(to).first(),
                toComment = workouts.observeWorkoutComment(to).first()?.text,
                fromSupersets = supersets.observeSupersetsOn(from).first(),
                toSupersets = supersets.observeSupersetsOn(to).first(),
                fromTime = times.observeWorkoutTime(from).first(),
                toTime = times.observeWorkoutTime(to).first(),
                kept = kept,
            )

        /** Moves the workout as [confirmed] describes it, if both days still hold that and the move is allowed. */
        suspend operator fun invoke(confirmed: WorkoutMovePlan): WorkoutMoveResult =
            WorkoutMove.refusal(confirmed)?.let { WorkoutMoveResult.Refused(it) }
                ?: transfers.moveWorkout(confirmed, rule)
    }
