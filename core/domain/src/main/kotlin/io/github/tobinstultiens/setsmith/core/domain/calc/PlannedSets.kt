package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** Why a planned set cannot be made done ([PlannedSets.doneRefusal]). */
enum class DoneRefusal {
    /** There is no such set any more. */
    NOT_FOUND,

    /** The set is done already. */
    NOT_PLANNED,

    /** The set is a drop whose set is still planned: a set is done before its drops. */
    PARENT_PLANNED,
}

/**
 * The weight of a drop from its set's weight and its percentage, in kilograms: [DropWeight.kilograms] with the
 * exercise's weight unit and step already chosen.
 */
fun interface DropWeightRule {
    fun kilograms(
        parentKg: Double,
        percent: Int,
    ): Double
}

/**
 * Planned sets (EFF-01; the screens are EFF-06): `docs/calculations.md`, "Which sets count: planned sets and drops".
 *
 * A logged set is done or planned ([WorkoutSet.isPlanned]). A planned set exists only in its day's workout: it counts
 * nowhere. The exclusion lives in two places, never on a screen:
 *
 * - the queries that read history (an exercise's logged sets, the History tab's pages, the goals' sets, the sets of a
 *   range of dates, the dates of workouts, the previous workout and the latest set) return done sets only;
 * - the calculations that are handed a whole day (totals, set counts and ticks, the shared text, the CSV export, the
 *   record rule, removal counts, superset rounds, the workout timer's rules, the calendar's days and pre-filling)
 *   take [done] first.
 *
 * A planned set is made done with values ([doneRefusal], [dropWeightsAfterDone]); a day's planned sets can be removed
 * together ([removal]). A copy of a planned set is planned and a move keeps the state; chains hold for planned and done
 * sets alike. A drop under a planned set is planned too: only a routine writes planned sets, and it writes the set and
 * its planned drops together.
 */
object PlannedSets {
    /** The done sets of [sets], in the order given. */
    fun done(sets: List<WorkoutSet>): List<WorkoutSet> = sets.filterNot { it.isPlanned }

    /** The planned sets of [sets], in the order given. */
    fun planned(sets: List<WorkoutSet>): List<WorkoutSet> = sets.filter { it.isPlanned }

    /** How many planned sets [sets] hold, a chain counting once ("2 sets, 1 planned"). */
    fun plannedCount(sets: List<WorkoutSet>): Int = DropChains.count(planned(sets))

    /** The ids removing the planned sets of a day whose sets are [daySets] deletes: every planned set of the day. */
    fun removal(daySets: List<WorkoutSet>): List<Long> = planned(daySets).map { it.id }

    /**
     * Why the set [setId] of [exerciseDay] (its exercise's sets of its day) cannot be made done, or null when it can:
     * it must be there and planned, and a drop's set must be done already.
     */
    fun doneRefusal(
        setId: Long,
        exerciseDay: List<WorkoutSet>,
    ): DoneRefusal? {
        val byId = exerciseDay.associateBy { it.id }
        val set = byId[setId]
        return when {
            set == null -> DoneRefusal.NOT_FOUND
            !set.isPlanned -> DoneRefusal.NOT_PLANNED
            DropChains.isChained(set, byId) && byId[set.parentSetId]?.isPlanned == true -> DoneRefusal.PARENT_PLANNED
            else -> null
        }
    }

    /**
     * The new weights of the drops of [parent] that are still planned, once [parent] is done with [parentKg]: each
     * planned drop made with a percentage gets the weight [rule] gives for that percentage of [parentKg]; a planned
     * drop whose weight was typed, and every done drop, keep theirs. Keyed by the drop's id; only weights that change.
     */
    fun dropWeightsAfterDone(
        parent: WorkoutSet,
        parentKg: Double,
        exerciseDay: List<WorkoutSet>,
        rule: DropWeightRule,
    ): Map<Long, Double> =
        DropChains
            .chains(exerciseDay)
            .firstOrNull { it.set.id == parent.id }
            ?.drops
            .orEmpty()
            .filter { it.isPlanned }
            .mapNotNull { drop -> drop.dropPercent?.let { drop to rule.kilograms(parentKg, it) } }
            .filter { (drop, kilograms) -> drop.weightKg != kilograms }
            .associate { (drop, kilograms) -> drop.id to kilograms }

    /**
     * The planned drops a routine writes under a planned set of [parentKg] for its planned [drops]: one per
     * percentage, largest first, each with the percentage and the weight [rule] gives for it.
     */
    fun routineDrops(
        parentKg: Double,
        drops: PlannedDrops,
        rule: DropWeightRule,
    ): List<Pair<Int, Double>> = drops.percents.map { it to rule.kilograms(parentKg, it) }

    /**
     * The planned set to select after [afterId] in [exerciseDay] (EFF-06: after saving a planned set the next one is
     * selected by itself): the first planned set after it in chain order ([DropChains.ordered]), else the first
     * planned one before it; null when none is left.
     */
    fun nextPlanned(
        exerciseDay: List<WorkoutSet>,
        afterId: Long?,
    ): WorkoutSet? {
        val ordered = DropChains.ordered(exerciseDay)
        val position = ordered.indexOfFirst { it.id == afterId }
        val plannedLater = ordered.drop(position + 1).firstOrNull { it.isPlanned && it.id != afterId }
        return plannedLater ?: ordered.firstOrNull { it.isPlanned && it.id != afterId }
    }

    /**
     * The planned set the training screen's form stands on by itself (EFF-06) in [exerciseDay], when the form was
     * standing on [standingId] (or on none): that set while it is still planned; else the next planned set after it
     * ([nextPlanned], so after saving set 3 the form goes on to set 4); null when none is left, and the form then adds
     * sets. A planned drop is never stood on this way: it waits under its set, and the form's drop state takes it
     * after its set is saved ([nextPlannedDrop], EFF-04).
     */
    fun formTarget(
        exerciseDay: List<WorkoutSet>,
        standingId: Long?,
    ): WorkoutSet? {
        val sets = DropChains.withoutDrops(exerciseDay)
        return sets.firstOrNull { it.id == standingId && it.isPlanned } ?: nextPlanned(sets, standingId)
    }

    /**
     * The planned drop the form's drop state takes next (EFF-04) after the set [setId] of [exerciseDay] (a set, or one
     * of its drops) was saved: the first drop of that set's chain that is still planned, in the order they were added;
     * null when none is left, or while the set itself is still planned (a set is done before its drops).
     */
    fun nextPlannedDrop(
        exerciseDay: List<WorkoutSet>,
        setId: Long,
    ): WorkoutSet? {
        val byId = exerciseDay.associateBy { it.id }
        val set = byId[setId] ?: return null
        val headId = if (DropChains.isChained(set, byId)) set.parentSetId else set.id
        val chain = DropChains.chains(exerciseDay).firstOrNull { it.set.id == headId } ?: return null
        if (chain.set.isPlanned) return null
        return chain.drops.firstOrNull { it.isPlanned && it.id != setId }
    }

    /**
     * Whether the planned set [setId] of [exerciseDay] has planned drops under it (EFF-04): once it is done its planned
     * drops come next, so the rest timer and a superset's jump wait for them.
     */
    fun hasPlannedDrops(
        exerciseDay: List<WorkoutSet>,
        setId: Long,
    ): Boolean =
        DropChains
            .chains(exerciseDay)
            .firstOrNull { it.set.id == setId }
            ?.drops
            .orEmpty()
            .any { it.isPlanned }
}
