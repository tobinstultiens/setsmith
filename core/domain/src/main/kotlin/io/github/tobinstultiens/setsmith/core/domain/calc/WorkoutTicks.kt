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
 *
 * A drop goes with its set (EFF-01, [DropChains.followHeads]): [dropsOf] holds each set's drops, a drop is ticked
 * exactly when its set is, and ticking or unticking a drop does so to its whole chain. Only the set's own id is ever
 * kept in [unticked].
 */
data class WorkoutTicks(
    val groups: List<TickGroup>,
    val unticked: Set<Long> = emptySet(),
    val dropsOf: Map<Long, List<Long>> = emptyMap(),
) {
    private val headOf: Map<Long, Long> by lazy {
        dropsOf.flatMap { (head, drops) -> drops.map { it to head } }.toMap()
    }

    /** Ids of all the day's sets in the day's order. */
    val setIds: List<Long> get() = groups.flatMap { it.setIds }

    /** The ids of the ticked sets in the day's order. */
    val tickedIds: List<Long> get() = setIds.filter(::isTicked)

    /** How many ticked sets there are, a set with its drops counting once (EFF-01). */
    val tickedCount: Int get() = tickedIds.count { it !in headOf }

    /** Something is ticked: sharing, copying or moving is possible. */
    val hasTicked: Boolean get() = setIds.any(::isTicked)

    /**
     * Every set of the day is ticked (an id in [unticked] that is not on the day does not count): moving them is
     * moving the whole workout, with its comment and time (GAP-02, `WorkoutMove.plan`).
     */
    val isAllTicked: Boolean get() = setIds.all(::isTicked)

    /** Whether the set [setId] is ticked; a drop is ticked when its set is. */
    fun isTicked(setId: Long): Boolean = (headOf[setId] ?: setId) !in unticked

    /** Every set of the exercise is ticked (an exercise that is not on the day counts as not). */
    fun isAllTicked(exerciseId: Long): Boolean = group(exerciseId)?.setIds?.all(::isTicked) ?: false

    /** None of the sets of the exercise is ticked. */
    fun isNoneTicked(exerciseId: Long): Boolean = group(exerciseId)?.setIds?.none(::isTicked) ?: true

    /** Ticks or unticks the set [setId]; for a drop, its set with all its drops. */
    fun withSet(
        setId: Long,
        ticked: Boolean,
    ): WorkoutTicks {
        val head = headOf[setId] ?: setId
        return copy(unticked = if (ticked) unticked - head else unticked + head)
    }

    /** Ticks ("tick all") or unticks ("untick all") every set of the exercise. */
    fun withExercise(
        exerciseId: Long,
        ticked: Boolean,
    ): WorkoutTicks {
        val ids = group(exerciseId)?.setIds.orEmpty()
        val heads = ids.filterNot { it in headOf }
        return copy(unticked = if (ticked) unticked - heads.toSet() else unticked + heads)
    }

    /** Unticks the exercise's sets when all are ticked, otherwise ticks them all: the tri-state box of its header. */
    fun toggleExercise(exerciseId: Long): WorkoutTicks = withExercise(exerciseId, ticked = !isAllTicked(exerciseId))

    /** Ticks or unticks every set of the day. */
    fun withAll(ticked: Boolean): WorkoutTicks =
        copy(unticked = if (ticked) emptySet() else setIds.filterNot { it in headOf }.toSet())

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
                dropsOf =
                    DropChains
                        .chains(sets)
                        .filter { it.drops.isNotEmpty() }
                        .associate { chain -> chain.set.id to chain.drops.map { it.id } },
            )
    }
}
