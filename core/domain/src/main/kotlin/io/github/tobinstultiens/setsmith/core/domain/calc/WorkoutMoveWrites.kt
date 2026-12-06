package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** What one superset of the day a workout is moved from becomes ([WorkoutMoveWrites.of]). */
sealed interface SupersetMoveStep {
    val supersetId: Long

    /**
     * The superset goes to the target day as it is (same id, name, colour and options), without its members
     * [leaving]: those that stay on the source day, or that are in a superset of the target day already. Written
     * before the sets move, so no member is ever left behind without a superset row of its own day.
     */
    data class Moved(
        override val supersetId: Long,
        val leaving: List<Long>,
    ) : SupersetMoveStep

    /**
     * The superset stays on the source day, which keeps at least two of its exercises; its members [leaving] have no
     * set left there and leave it (empty when every member keeps sets there).
     */
    data class Stays(
        override val supersetId: Long,
        val leaving: List<Long>,
    ) : SupersetMoveStep

    /** Fewer than two of its exercises are left on either day for it: it is deleted, its sets stay as they are. */
    data class Dissolved(
        override val supersetId: Long,
    ) : SupersetMoveStep
}

/**
 * Everything a move writes, decided before anything is written (LOG-08, GAP-02):
 *
 * - [moves]: where each moved set goes on the target day (its id, set order and exercise position there), in the
 *   source day's order;
 * - [sourceOrder]: the sets that stay on the source day and get another set order or exercise position there, so the
 *   day closes ranks;
 * - [supersets]: one step per superset of the source day, in its order;
 * - [created]: supersets that stay on the source day and are also made on the target day as new supersets (same
 *   name, colour and options) for their members that arrive there, by the copy rule ([SupersetTransfer.carried]);
 * - [recordExerciseIds]: the exercises whose personal record marks are rebuilt afterwards, each once: every exercise
 *   that lost sets on the source day and got them on the target day. A mark depends on all sets of an exercise, so
 *   rebuilding an exercise covers both days.
 *
 * The workout comment and the workout time are decided by the plan the user confirmed ([WorkoutMove.plan]).
 */
data class MoveWrites(
    val moves: List<SetMove>,
    val sourceOrder: List<SetMove>,
    val supersets: List<SupersetMoveStep>,
    val created: List<CarriedSuperset>,
    val recordExerciseIds: List<Long>,
)

/**
 * What moving part or all of a day's workout writes (GAP-02 on top of LOG-08 and LOG-11). See `docs/calculations.md`,
 * "Copying and moving a workout" and "Supersets".
 *
 * - **Sets.** The sets that are not kept move, keeping their ids, values, comments, ticks and relative order; on the
 *   target day they land by [WorkoutTransfer.landings]: an exercise the day already has keeps its place and gets the
 *   moved sets after its own, the others follow the day's exercises in the source day's order.
 * - **The source day closes ranks.** Its remaining exercises get the positions 0, 1, 2, ... in their order (members of
 *   a superset kept together, [SupersetOrder.grouped]), and the remaining sets of an exercise that lost sets are
 *   numbered 1, 2, 3, ... in their order. Exercises that lost no set keep their set numbers.
 * - **Supersets** follow the rule for supersets with fewer than two exercises on both days. On the source day a
 *   superset keeps the members that still have sets there; on the target day it gets the members that arrive there,
 *   minus those already in a superset of the target day ([SupersetTransfer.carried]). It keeps its identity on the
 *   day that still has at least two of its exercises: the source day ([SupersetMoveStep.Stays]; if the target day
 *   gets two or more of them as well, they become a new superset there with the same name, colour and options,
 *   [MoveWrites.created], as a copy makes one), otherwise the target day ([SupersetMoveStep.Moved]). With fewer than
 *   two on both days it is [SupersetMoveStep.Dissolved].
 *
 * With nothing kept this is exactly the move of a whole workout: every set moves, nothing stays to renumber, and every
 * superset is moved as it is or dissolved, as LOG-08 always did.
 */
object WorkoutMoveWrites {
    /**
     * The writes of moving the sets of [fromSets] that are not in [kept] to a day that holds [toSets], with the
     * supersets [fromSupersets] of the source day and [toSupersets] of the target day.
     */
    fun of(
        fromSets: List<WorkoutSet>,
        kept: Set<Long>,
        toSets: List<WorkoutSet>,
        fromSupersets: List<Superset>,
        toSupersets: List<Superset>,
    ): MoveWrites {
        // A drop goes with its set (EFF-01), as in WorkoutMove.plan.
        val movingIds = DropChains.followHeads(fromSets.map { it.id } - kept, fromSets)
        val (moving, staying) = fromSets.partition { it.id in movingIds }
        val stayingExercises = staying.mapTo(mutableSetOf()) { it.exerciseId }
        val arriving = moving.mapTo(mutableSetOf()) { it.exerciseId }
        val carried = SupersetTransfer.carried(fromSupersets, arriving, toSupersets).associateBy { it.source.id }
        val steps = mutableListOf<SupersetMoveStep>()
        val created = mutableListOf<CarriedSuperset>()
        val remainingGroups = mutableListOf<List<Long>>()
        for (superset in fromSupersets) {
            val remaining = superset.exerciseIds.filter { it in stayingExercises }
            val there = carried[superset.id]
            when {
                remaining.size >= SupersetRules.MIN_EXERCISES -> {
                    steps += SupersetMoveStep.Stays(superset.id, superset.exerciseIds - remaining.toSet())
                    remainingGroups += remaining
                    if (there != null) created += there
                }

                there != null -> {
                    steps += SupersetMoveStep.Moved(superset.id, superset.exerciseIds - there.exerciseIds.toSet())
                }

                else -> {
                    steps += SupersetMoveStep.Dissolved(superset.id)
                }
            }
        }
        val lostSets = arriving.intersect(stayingExercises)
        return MoveWrites(
            moves = WorkoutMove.moves(moving, toSets),
            sourceOrder = closedRanks(staying, remainingGroups, lostSets),
            supersets = steps,
            created = created,
            recordExerciseIds = WorkoutOrder.exerciseIds(moving),
        )
    }

    /**
     * The sets of [staying] (one day's) whose set order or exercise position changes when the day closes ranks: the
     * exercises at 0, 1, 2, ... in the day's order with the [supersets] together, and the sets of the exercises in
     * [renumbered] at 1, 2, 3, ...
     */
    private fun closedRanks(
        staying: List<WorkoutSet>,
        supersets: List<List<Long>>,
        renumbered: Set<Long>,
    ): List<SetMove> {
        val positions =
            SupersetOrder
                .grouped(WorkoutOrder.exerciseIds(staying), supersets)
                .withIndex()
                .associate { (index, exerciseId) -> exerciseId to index }
        return WorkoutOrder
            .sort(staying)
            .groupBy { it.exerciseId }
            .flatMap { (exerciseId, sets) ->
                val position = positions.getValue(exerciseId)
                sets.withIndex().mapNotNull { (index, set) ->
                    val order = if (exerciseId in renumbered) index + 1 else set.order
                    SetMove(set.id, order, position).takeIf { order != set.order || position != set.exercisePosition }
                }
            }
    }
}
