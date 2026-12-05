package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** One exercise of a day with the ids of its sets in the day's set order. */
data class TickGroup(
    val exerciseId: Long,
    val setIds: List<Long>,
)

/**
 * The tick list of a day: which of its sets are ticked, when a screen lets the user choose a part of a workout
 * (the review of "Share workout", the copy screen, and later moving part of a workout). Everything is ticked at
 * first; only what the user unticked is kept in [unticked], so a set logged meanwhile starts ticked and an id that
 * is no longer on the day is ignored. The exercises are [groups], in the day's order ([of]).
 *
 * Every change returns a new list; [unticked] is what a screen keeps in its saved state.
 */
data class WorkoutTicks(
    val groups: List<TickGroup>,
    val unticked: Set<Long> = emptySet(),
) {
    /** Ids of all the day's sets in the day's order. */
    val setIds: List<Long> get() = groups.flatMap { it.setIds }

    /** The ids of the ticked sets in the day's order. */
    val tickedIds: List<Long> get() = setIds.filter { it !in unticked }

    /** Something is ticked: sharing, copying or moving is possible. */
    val hasTicked: Boolean get() = groups.any { group -> group.setIds.any { it !in unticked } }

    /**
     * Every set of the day is ticked (an id in [unticked] that is not on the day does not count): moving them is
     * moving the whole workout, with its comment and time (GAP-02, `WorkoutMove.plan`).
     */
    val isAllTicked: Boolean get() = groups.all { group -> group.setIds.none { it in unticked } }

    fun isTicked(setId: Long): Boolean = setId !in unticked

    /** Every set of the exercise is ticked (an exercise that is not on the day counts as not). */
    fun isAllTicked(exerciseId: Long): Boolean = group(exerciseId)?.setIds?.all { it !in unticked } ?: false

    /** None of the sets of the exercise is ticked. */
    fun isNoneTicked(exerciseId: Long): Boolean = group(exerciseId)?.setIds?.all { it in unticked } ?: true

    /** Ticks or unticks the set [setId]. */
    fun withSet(
        setId: Long,
        ticked: Boolean,
    ): WorkoutTicks = copy(unticked = if (ticked) unticked - setId else unticked + setId)

    /** Ticks ("tick all") or unticks ("untick all") every set of the exercise. */
    fun withExercise(
        exerciseId: Long,
        ticked: Boolean,
    ): WorkoutTicks {
        val ids = group(exerciseId)?.setIds.orEmpty()
        return copy(unticked = if (ticked) unticked - ids.toSet() else unticked + ids)
    }

    /** Unticks the exercise's sets when all are ticked, otherwise ticks them all: the tri-state box of its header. */
    fun toggleExercise(exerciseId: Long): WorkoutTicks = withExercise(exerciseId, ticked = !isAllTicked(exerciseId))

    /** Ticks or unticks every set of the day. */
    fun withAll(ticked: Boolean): WorkoutTicks = copy(unticked = if (ticked) emptySet() else setIds.toSet())

    /** The [sets] that are ticked, in the day's order (`WorkoutOrder`). */
    fun tickedSets(sets: List<WorkoutSet>): List<WorkoutSet> {
        val ticked = tickedIds.toSet()
        return WorkoutOrder.sort(sets.filter { it.id in ticked })
    }

    private fun group(exerciseId: Long): TickGroup? = groups.firstOrNull { it.exerciseId == exerciseId }

    companion object {
        /** The tick list of one day's [sets] (any order), exercises and sets in workout order, with [unticked]. */
        fun of(
            sets: List<WorkoutSet>,
            unticked: Set<Long> = emptySet(),
        ): WorkoutTicks =
            WorkoutTicks(
                groups =
                    WorkoutOrder
                        .sort(sets)
                        .groupBy { it.exerciseId }
                        .map { (exerciseId, exerciseSets) -> TickGroup(exerciseId, exerciseSets.map { it.id }) },
                unticked = unticked,
            )
    }
}
