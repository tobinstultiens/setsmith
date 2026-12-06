package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/** Where a set copied or moved to another day lands there: its set [order] and its exercise's [exercisePosition]. */
data class SetLanding(
    val order: Int,
    val exercisePosition: Int,
)

/**
 * Copying sets of one day to another (LOG-08: "Copy workout" and "Copy previous workout"), and where copied or moved
 * sets land in the target day's order. See `docs/calculations.md`, "Copying and moving a workout".
 */
object WorkoutTransfer {
    /**
     * Where [incoming] (sets of one source day, in that day's workout order) land on a day that holds [targetDay]:
     *
     * - An exercise the target day already has keeps its place there; its incoming sets follow its own sets, numbered
     *   on from its last set (the rule a replace follows).
     * - Exercises the target day does not have go after the target day's exercises, in the order they had on the
     *   source day, numbered from 1.
     * - Sets keep their relative order.
     *
     * The result has one landing per incoming set, in the same order.
     */
    fun landings(
        incoming: List<WorkoutSet>,
        targetDay: List<WorkoutSet>,
    ): List<SetLanding> {
        val existingPositions = targetDay.associate { it.exerciseId to it.exercisePosition }
        val lastOrders =
            targetDay
                .groupBy {
                    it.exerciseId
                }.mapValuesTo(mutableMapOf()) { (_, sets) -> sets.maxOf { it.order } }
        val newPositions = mutableMapOf<Long, Int>()
        var nextPosition = (targetDay.maxOfOrNull { it.exercisePosition } ?: -1) + 1
        return incoming.map { set ->
            val position =
                existingPositions[set.exerciseId] ?: newPositions.getOrPut(set.exerciseId) { nextPosition++ }
            val order = (lastOrders[set.exerciseId] ?: 0) + 1
            lastOrders[set.exerciseId] = order
            SetLanding(order, position)
        }
    }

    /**
     * The new sets "Copy workout" stores on [target], which holds [targetDay], for the [picks] among the sets of
     * the source day [sourceDay]. A copy is a new set with the pick's values and the source set's set type; it is not
     * completed, has no comment, no effort and no record mark of its own. It keeps what was planned for the source set
     * (its plan and drop percentage) and whether it is planned (EFF-01: a copy of a planned set is planned). Copies are
     * in the source day's workout order and land as [landings] says. Picks of sets that are not in [sourceDay] are
     * left out.
     *
     * Drops (EFF-01) go with their set ([DropChains.followHeads]): a picked set takes its drops (a drop without a pick
     * of its own keeps its values), a picked drop whose set is not picked is left out. A copied drop names the copy of
     * its set by its place among the copies ([DropChainWrites.batchRef]); the writer links them in its transaction.
     */
    fun copies(
        sourceDay: List<WorkoutSet>,
        picks: List<CopyPick>,
        targetDay: List<WorkoutSet>,
        target: LocalDate,
    ): List<WorkoutSet> {
        val values = picks.associate { it.setId to it.values }
        val taken = DropChains.followHeads(values.keys, sourceDay)
        val incoming = WorkoutOrder.sort(sourceDay).filter { it.id in taken }
        val byId = sourceDay.associateBy { it.id }
        val indexOf = incoming.withIndex().associate { (index, set) -> set.id to index }
        return incoming.zip(landings(incoming, targetDay)) { source, landing ->
            val copied = values[source.id] ?: SetValues.of(source)
            val parentIndex = source.takeIf { DropChains.isChained(it, byId) }?.parentSetId?.let(indexOf::get)
            WorkoutSet(
                id = 0,
                exerciseId = source.exerciseId,
                date = target,
                order = landing.order,
                weightKg = copied.weightKg,
                reps = copied.reps,
                distanceMetres = copied.distanceMetres,
                distanceUnit = copied.distanceUnit,
                durationSeconds = copied.durationSeconds,
                comment = "",
                isCompleted = false,
                isPersonalRecord = false,
                setType = source.setType,
                parentSetId = parentIndex?.let(DropChainWrites::batchRef),
                exercisePosition = landing.exercisePosition,
                plan = source.plan,
                dropPercent = source.dropPercent,
                isPlanned = source.isPlanned,
            )
        }
    }

    /**
     * The new sets "Log all" of a routine day (RTN-03) stores on [target], which holds [targetDay], for [logged] (in
     * the routine day's order): made like the copies of "Copy workout" ([copies]: values only, not completed, no
     * comment, no record mark, a normal set) and landing by the same rule ([landings]): an exercise the day already
     * has keeps its place and gets the sets after its own, the others follow the day's exercises in the routine's
     * order. Each keeps what the routine planned for it ([RoutineLogSet.plan]) and its state ([RoutineLogSet.isPlanned]);
     * a drop ([RoutineLogSet.parentIndex]) names its set by its place in [logged] ([DropChainWrites.batchRef]). Sets of
     * an exercise that is not [isKnown] (deleted meanwhile) are left out.
     */
    fun logged(
        logged: List<RoutineLogSet>,
        targetDay: List<WorkoutSet>,
        target: LocalDate,
        isKnown: (Long) -> Boolean = { true },
    ): List<WorkoutSet> {
        val incoming =
            known(logged, isKnown).map { set ->
                WorkoutSet(
                    exerciseId = set.exerciseId,
                    date = target,
                    weightKg = set.values.weightKg,
                    reps = set.values.reps,
                    distanceMetres = set.values.distanceMetres,
                    distanceUnit = set.values.distanceUnit,
                    durationSeconds = set.values.durationSeconds,
                    setType = if (set.parentIndex != null) SetType.DROP else SetType.NORMAL,
                    parentSetId = set.parentIndex?.let(DropChainWrites::batchRef),
                    plan = set.plan,
                    dropPercent = set.dropPercent,
                    isPlanned = set.isPlanned,
                )
            }
        return incoming.zip(landings(incoming, targetDay)) { set, landing ->
            set.copy(order = landing.order, exercisePosition = landing.exercisePosition)
        }
    }

    /**
     * The sets of [logged] whose exercise [isKnown] (one deleted meanwhile is left out), with every drop's
     * [RoutineLogSet.parentIndex] pointing at its set's new place. A drop is of its set's exercise, so the two are
     * kept or left out together.
     */
    private fun known(
        logged: List<RoutineLogSet>,
        isKnown: (Long) -> Boolean,
    ): List<RoutineLogSet> {
        val kept = logged.withIndex().filter { isKnown(it.value.exerciseId) }
        val newIndex = kept.withIndex().associate { (new, old) -> old.index to new }
        return kept.map { (_, set) -> set.copy(parentIndex = set.parentIndex?.let(newIndex::get)) }
    }

    /** Every set of [sourceDay] picked with its own values, as "Copy previous workout" copies a whole day. */
    fun wholeDay(sourceDay: List<WorkoutSet>): List<CopyPick> = sourceDay.map { CopyPick(it.id, SetValues.of(it)) }

    /** The day "Copy previous workout" copies to [date]: the latest of [workoutDates] strictly before it, or null. */
    fun previousWorkoutDate(
        workoutDates: Collection<LocalDate>,
        date: LocalDate,
    ): LocalDate? = workoutDates.filter { it < date }.maxOrNull()

    /**
     * Whether the source day of a copy still holds what the user saw: the same sets, of the same exercises, with the
     * same values, set types, chains and states (done or planned), in the same order. Ticks, comments and record marks
     * do not matter to a copy.
     */
    fun sourceIsUnchanged(
        seen: List<WorkoutSet>,
        now: List<WorkoutSet>,
    ): Boolean = copiedContent(seen) == copiedContent(now)

    private fun copiedContent(day: List<WorkoutSet>): List<CopiedContent> =
        WorkoutOrder.sort(day).map {
            CopiedContent(it.id, it.exerciseId, SetValues.of(it), it.setType, it.parentSetId, it.isPlanned)
        }

    private data class CopiedContent(
        val id: Long,
        val exerciseId: Long,
        val values: SetValues,
        val setType: SetType,
        val parentSetId: Long?,
        val isPlanned: Boolean,
    )
}
