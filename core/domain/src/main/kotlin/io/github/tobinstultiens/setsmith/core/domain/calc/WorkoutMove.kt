package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import java.time.LocalDate

/**
 * Moving a day's workout to another date (LOG-08): all its sets, with their values, comments, ticks, set types and
 * ids, its workout comment and its workout time (LOG-10, [WorkoutTimeRules.afterMove]: a target day with a time of
 * its own keeps it, and the moved day's time is dropped, which the question before the move says). Only the date and
 * the places in the day's order of the moved sets change. When the target day already has sets or a comment the user
 * confirms first, and the moved workout is appended: the sets land as [WorkoutTransfer.landings] says, and the
 * comments are joined ([joinedComment]). See `docs/calculations.md`, "Copying and moving a workout".
 *
 * Part of a workout (GAP-02): the sets the user unticked in the review are kept on the day ([plan]'s `kept`); only the
 * others move, and the workout comment and time stay with the day unless every set moves. A drop moves with its set
 * (EFF-01), and a planned set stays planned. What the move writes is [WorkoutMoveWrites].
 */
object WorkoutMove {
    /**
     * What a move of the workout of [from] ([fromSets], [fromComment], [fromSupersets], [fromTime]) to [to]
     * ([toSets], [toComment], [toSupersets], [toTime]) involves, when the sets [kept] stay on [from] (the ones the
     * user unticked; ids that are not on the day are ignored). The workout comment and time move only when no set of
     * the day is kept, so with [kept] empty this is the move of the whole workout.
     */
    fun plan(
        from: LocalDate,
        to: LocalDate,
        fromSets: List<WorkoutSet>,
        fromComment: String?,
        toSets: List<WorkoutSet>,
        toComment: String?,
        fromSupersets: List<Superset> = emptyList(),
        toSupersets: List<Superset> = emptyList(),
        fromTime: WorkoutTime? = null,
        toTime: WorkoutTime? = null,
        kept: Set<Long> = emptySet(),
    ): WorkoutMovePlan {
        // A drop goes with its set (EFF-01): it moves when its set moves, whatever was asked for the drop itself.
        val movingIds = DropChains.followHeads(fromSets.map { it.id } - kept, fromSets)
        val (moving, staying) = fromSets.partition { it.id in movingIds }
        val whole = staying.isEmpty()
        return WorkoutMovePlan(
            from = from,
            to = to,
            moved =
                snapshot(
                    moving,
                    fromComment.takeIf { whole },
                    fromSupersets,
                    fromTime.takeIf { whole },
                ),
            target =
                if (from == to) {
                    snapshot(fromSets, fromComment, fromSupersets, fromTime)
                } else {
                    snapshot(toSets, toComment, toSupersets, toTime)
                },
            kept = staying.map { it.id }.sorted(),
        )
    }

    private fun snapshot(
        sets: List<WorkoutSet>,
        comment: String?,
        supersets: List<Superset>,
        time: WorkoutTime?,
    ) = WorkoutDaySnapshot(
        setIds = sets.map { it.id }.sorted(),
        exerciseCount = sets.map { it.exerciseId }.distinct().size,
        comment = comment,
        supersets = SupersetTransfer.fingerprint(supersets),
        time = time,
        uncountedSets = sets.size - SetCounting.count(sets),
    )

    /**
     * Whether the user is asked first: the target day already has sets or a workout comment, or both days have a
     * workout time, so the moved day's time would be dropped ([WorkoutTimeRules.dropsMovedRecord]).
     */
    fun needsConfirmation(plan: WorkoutMovePlan): Boolean = !plan.target.isEmpty || dropsMovedTime(plan)

    /** Whether the move drops the moved day's workout time because the target day keeps its own. */
    fun dropsMovedTime(plan: WorkoutMovePlan): Boolean =
        WorkoutTimeRules.dropsMovedRecord(plan.moved.time, plan.target.time)

    /** The workout time of the target day after [plan] ([WorkoutTimeRules.afterMove]). */
    fun timeAfter(plan: WorkoutMovePlan): WorkoutTime? =
        WorkoutTimeRules.afterMove(plan.moved.time, plan.target.time, plan.to)

    /**
     * The workout comment of the target day after the move: the target's comment, a line break and the moved one,
     * when both days have one; otherwise whichever exists, or null. Nothing is cut off; a joined comment longer than
     * [CommentText.MAX_LENGTH] refuses the move instead ([refusal]).
     */
    fun joinedComment(
        targetComment: String?,
        movedComment: String?,
    ): String? =
        when {
            targetComment == null -> movedComment
            movedComment == null -> targetComment
            else -> "$targetComment\n$movedComment"
        }

    /** The workout comment of the target day after [plan]. */
    fun joinedComment(plan: WorkoutMovePlan): String? = joinedComment(plan.target.comment, plan.moved.comment)

    /** Why [plan] cannot be carried out, or null when it can. */
    fun refusal(plan: WorkoutMovePlan): MoveRefusal? =
        when {
            plan.from == plan.to -> MoveRefusal.SAME_DAY
            plan.moved.setIds.isEmpty() -> MoveRefusal.NOTHING_TO_MOVE
            (joinedComment(plan)?.length ?: 0) > CommentText.MAX_LENGTH -> MoveRefusal.COMMENT_TOO_LONG
            else -> null
        }

    /**
     * Where every set of [fromSets] goes on a day holding [toSets]: in the source day's workout order, landing as
     * [WorkoutTransfer.landings] says. The sets keep their ids; only their date, set order and exercise position
     * change.
     */
    fun moves(
        fromSets: List<WorkoutSet>,
        toSets: List<WorkoutSet>,
    ): List<SetMove> {
        val incoming = WorkoutOrder.sort(fromSets)
        return incoming.zip(WorkoutTransfer.landings(incoming, toSets)) { set, landing ->
            SetMove(set.id, landing.order, landing.exercisePosition)
        }
    }
}
