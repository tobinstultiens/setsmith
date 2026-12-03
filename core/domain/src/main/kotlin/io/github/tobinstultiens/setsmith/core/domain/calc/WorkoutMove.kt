package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/**
 * Moving a day's workout to another date (LOG-08): all its sets, with their values, comments, ticks, set types and
 * ids, and its workout comment. Only the date and the places in the day's order of the moved sets change. When the
 * target day already has sets or a comment the user confirms first, and the moved workout is appended: the sets land
 * as [WorkoutTransfer.landings] says, and the comments are joined ([joinedComment]). See `docs/calculations.md`,
 * "Copying and moving a workout".
 */
object WorkoutMove {
    /**
     * What a move of the workout of [from] ([fromSets], [fromComment], [fromSupersets]) to [to] ([toSets],
     * [toComment], [toSupersets]) involves.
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
    ): WorkoutMovePlan =
        WorkoutMovePlan(
            from = from,
            to = to,
            moved = snapshot(fromSets, fromComment, fromSupersets),
            target =
                if (from == to) {
                    snapshot(fromSets, fromComment, fromSupersets)
                } else {
                    snapshot(toSets, toComment, toSupersets)
                },
        )

    private fun snapshot(
        sets: List<WorkoutSet>,
        comment: String?,
        supersets: List<Superset>,
    ) = WorkoutDaySnapshot(
        setIds = sets.map { it.id }.sorted(),
        exerciseCount = sets.map { it.exerciseId }.distinct().size,
        comment = comment,
        supersets = SupersetTransfer.fingerprint(supersets),
    )

    /** Whether the user is asked first: the target day already has sets or a workout comment. */
    fun needsConfirmation(plan: WorkoutMovePlan): Boolean = !plan.target.isEmpty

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
