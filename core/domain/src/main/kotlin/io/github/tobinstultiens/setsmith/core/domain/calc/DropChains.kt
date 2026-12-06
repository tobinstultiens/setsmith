package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** A set and the drops that follow it (EFF-01), in the order they were added. A set without drops has none. */
data class SetChain(
    val set: WorkoutSet,
    val drops: List<WorkoutSet> = emptyList(),
) {
    /** The set, then its drops. */
    val sets: List<WorkoutSet> get() = listOf(set) + drops
}

/**
 * How drop sets hang together (EFF-01); `docs/calculations.md`, "Drop sets and chains". A drop ([WorkoutSet.isDrop])
 * belongs to the set its [WorkoutSet.parentSetId] names; that set with its drops is a **chain**.
 *
 * - A drop is **chained** when its parent is among the sets being looked at and is not a drop itself. The parent is
 *   always a set of the same exercise and date, so any list that holds whole days holds whole chains. A drop whose
 *   parent is missing (which no write of the app leaves behind) counts as a set of its own ([heads]), so nothing is
 *   ever lost from a count; it is still a drop, so it still holds no record.
 * - A chain is **one set** wherever sets are counted ([count]), and its sets are numbered as if the drops were not
 *   there ([numbered]). The weight, reps and volume of drops count in every total; best-of values (records, estimated
 *   one-rep max, top set, maxima) leave drops out ([withoutDrops]).
 * - Within a day a set's drops come directly after it, in the order they were added ([ordered]).
 * - Ticking, copying and moving part of a day: a drop goes with its set ([followHeads]).
 *
 * The writes that keep chains whole are [DropChainWrites]. Everything here is pure.
 */
object DropChains {
    /** The sets of [sets] that count as a set: every set that is not a chained drop, in the order given. */
    fun heads(sets: List<WorkoutSet>): List<WorkoutSet> {
        val byId = sets.associateBy { it.id }
        return sets.filterNot { isChained(it, byId) }
    }

    /** How many sets [sets] are when a chain counts once. */
    fun count(sets: List<WorkoutSet>): Int = heads(sets).size

    /** [sets] without any drop, for the best-of values a drop never holds (records, estimates, maxima, top set). */
    fun withoutDrops(sets: List<WorkoutSet>): List<WorkoutSet> = sets.filterNot { it.isDrop }

    /**
     * The chains of [sets]: one per head ([heads]), in the order the heads are given, each with its chained drops in
     * the order they were added (set order, then id).
     */
    fun chains(sets: List<WorkoutSet>): List<SetChain> {
        val byId = sets.associateBy { it.id }
        val drops =
            sets
                .filter { isChained(it, byId) }
                .sortedWith(setOrder)
                .groupBy { it.parentSetId }
        return heads(sets).map { SetChain(it, drops[it.id].orEmpty()) }
    }

    /**
     * The sets of one exercise on one day in chain order: the sets that count as sets by set order (then id), each
     * directly followed by its drops in the order they were added. A day written by the app is already stored in
     * this order; reading it this way keeps it so even for a day that is not.
     */
    fun ordered(exerciseDay: List<WorkoutSet>): List<WorkoutSet> =
        chains(exerciseDay.sortedWith(setOrder)).flatMap { it.sets }

    /**
     * The sets of one exercise on one day in chain order ([ordered]), numbered as if drops were not there: the sets
     * that count are 1, 2, 3, ..., and each drop carries the number of the set it follows ("drop of set 2") and is
     * marked [NumberedSet.isDrop].
     */
    fun numbered(exerciseDay: List<WorkoutSet>): List<NumberedSet> =
        chains(exerciseDay.sortedWith(setOrder)).flatMapIndexed { index, chain ->
            listOf(NumberedSet(index + 1, chain.set)) + chain.drops.map { NumberedSet(index + 1, it, isDrop = true) }
        }

    /**
     * The ids of [sets] that are selected when [selected] is ticked and every drop goes with its set: a set that
     * counts as a set ([heads]) is selected when it is in [selected], a chained drop exactly when its set is, whatever
     * [selected] says about the drop. Ids that are not in [sets] are left out. Used by copying (a ticked set takes its
     * drops, a drop never goes without its set), moving part of a workout and the tick lists.
     */
    fun followHeads(
        selected: Collection<Long>,
        sets: List<WorkoutSet>,
    ): Set<Long> {
        val byId = sets.associateBy { it.id }
        val chosen = selected.toSet()
        return sets
            .filter { set -> if (isChained(set, byId)) set.parentSetId in chosen else set.id in chosen }
            .mapTo(mutableSetOf()) { it.id }
    }

    /**
     * The set a new drop follows (EFF-03): with a [selected] set, that set, or its parent when it is a chained drop;
     * without one, the last set of [exerciseDay] (one exercise's sets of one day) that counts as a set: a done one
     * (EFF-06, a planned set takes no drop until it is done). Null when the day has none.
     */
    fun dropParentFor(
        selected: WorkoutSet?,
        exerciseDay: List<WorkoutSet>,
    ): WorkoutSet? {
        val byId = exerciseDay.associateBy { it.id }
        if (selected != null) {
            return if (isChained(selected, byId)) byId[selected.parentSetId] else selected
        }
        return heads(PlannedSets.done(exerciseDay.sortedWith(setOrder))).lastOrNull()
    }

    /** Whether [set] is a drop whose parent is in [byId] and is not a drop itself. */
    internal fun isChained(
        set: WorkoutSet,
        byId: Map<Long, WorkoutSet>,
    ): Boolean {
        if (!set.isDrop) return false
        val parent = set.parentSetId?.let(byId::get)
        return parent != null && !parent.isDrop
    }

    internal val setOrder = compareBy<WorkoutSet>({ it.order }, { it.id })
}
