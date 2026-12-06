package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * Which logged sets count, and how (EFF-01); `docs/calculations.md`, "Which sets count". Every calculation that is
 * handed sets goes through one of these, so the rule lives in one place:
 *
 * - a planned set ([WorkoutSet.isPlanned]) counts nowhere ([PlannedSets]);
 * - of the done sets, a set with its drops counts as one set ([count], [DropChains]);
 * - the weight, reps and volume of drops count in every total ([totals]);
 * - a drop never holds a best-of value: personal records, estimated one-rep max, top set, maxima ([bests]).
 */
object SetCounting {
    /** The sets of [sets] that count in totals: the done ones, drops included, in the order given. */
    fun totals(sets: List<WorkoutSet>): List<WorkoutSet> = PlannedSets.done(sets)

    /** The sets of [sets] a best-of value may come from: done and not a drop, in the order given. */
    fun bests(sets: List<WorkoutSet>): List<WorkoutSet> = DropChains.withoutDrops(PlannedSets.done(sets))

    /** How many sets [sets] are: done sets, a chain counting once. */
    fun count(sets: List<WorkoutSet>): Int = DropChains.count(PlannedSets.done(sets))

    /** The done sets of [sets] that count as a set (a chain's set, not its drops), in the order given. */
    fun counted(sets: List<WorkoutSet>): List<WorkoutSet> = DropChains.heads(PlannedSets.done(sets))
}
