package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * What a point of an exercise graph came from (UI-06b): the one set that gives the day's value, or, for a metric
 * that is a total over the day, how many sets the day has. The rule is in `docs/calculations.md`, "Exercise graphs".
 */
sealed interface GraphPointSource {
    /** The day's value is that of this one set. */
    data class SingleSet(
        val set: WorkoutSet,
    ) : GraphPointSource

    /** The day's value is a total over its [count] sets. */
    data class DaySets(
        val count: Int,
    ) : GraphPointSource
}

/** A day's value of a metric in stored units, with where it came from. */
internal data class SourcedValue(
    val value: Double,
    val source: GraphPointSource,
)

/**
 * The value and set behind a "best of the day" metric: the set with the greatest (or, with [lowest], the least)
 * [key], and of several sets with the same key the earliest of the day (position, then id:
 * [PersonalRecords.earliestFirst]). Sets whose key is null do not take part, and neither do drops or planned sets
 * ([SetCounting.bests]). Value and set come from this one
 * pass, so they cannot disagree.
 */
internal fun bestOfDay(
    day: List<WorkoutSet>,
    lowest: Boolean = false,
    key: (WorkoutSet) -> Number?,
): SourcedValue? {
    val keyed = SetCounting.bests(day).mapNotNull { set -> key(set)?.let { it.toDouble() to set } }
    val byKey = if (lowest) compareBy<Pair<Double, WorkoutSet>> { it.first } else compareByDescending { it.first }
    val best = keyed.sortedWith(byKey.thenBy(PersonalRecords.earliestFirst) { it.second }).firstOrNull()
    return best?.let { (value, set) -> SourcedValue(value, GraphPointSource.SingleSet(set)) }
}
