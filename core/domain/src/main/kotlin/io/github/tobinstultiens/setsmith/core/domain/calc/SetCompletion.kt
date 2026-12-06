package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * How many of an exercise's done sets are ticked off ([completed]) out of all of them ([total]), and how many sets
 * are still [planned] (EFF-06: named beside the count, "2 sets, 1 planned"; a planned set is not part of [total]).
 */
data class CompletionProgress(
    val completed: Int,
    val total: Int,
    val planned: Int = 0,
) {
    /** Sets still to do: the done sets not ticked yet and the planned ones. */
    val remaining: Int get() = total - completed + planned

    /** Whether the exercise has sets, all of them are ticked and none is still planned. */
    val isComplete: Boolean get() = total > 0 && completed == total && planned == 0
}

/** The progress of one exercise of a day. */
data class ExerciseProgress(
    val exerciseId: Long,
    val progress: CompletionProgress,
)

/** The rules of ticking sets off (LOG-09): progress, which set to select next and which exercise to offer next. */
object SetCompletion {
    /**
     * Completed and total count of [sets], which belong to one exercise: a set with its drops is one set, ticked when
     * the set is, and planned sets do not count ([SetCounting.counted]); they are counted apart, a chain once
     * ([PlannedSets.plannedCount]).
     */
    fun progress(sets: List<WorkoutSet>): CompletionProgress {
        val counted = SetCounting.counted(sets)
        return CompletionProgress(counted.count { it.isCompleted }, counted.size, PlannedSets.plannedCount(sets))
    }

    /**
     * The progress per exercise of a day, from the day's [sets] in workout order; the exercises are listed in the
     * order they first appear. An exercise without sets does not appear.
     */
    fun dayProgress(sets: List<WorkoutSet>): List<ExerciseProgress> =
        sets
            .groupBy { it.exerciseId }
            .map { (exerciseId, exerciseSets) -> ExerciseProgress(exerciseId, progress(exerciseSets)) }

    /**
     * The set to select after [tickedSetId] was ticked: the next incomplete set after it in [sets] (one exercise's
     * sets in order), or, when none follows, the first incomplete one. The ticked set counts as complete whatever
     * [sets] says, so the answer does not depend on whether the stored flag has been read back yet. Null when no
     * other set is incomplete. A drop is never selected this way: it goes with its set (EFF-01).
     */
    fun nextSetToSelect(
        sets: List<WorkoutSet>,
        tickedSetId: Long,
    ): WorkoutSet? {
        val heads = DropChains.heads(sets).mapTo(mutableSetOf()) { it.id }
        val incomplete = { set: WorkoutSet -> !set.isCompleted && set.id != tickedSetId && set.id in heads }
        val position = sets.indexOfFirst { it.id == tickedSetId }
        return sets.drop(position + 1).firstOrNull(incomplete) ?: sets.firstOrNull(incomplete)
    }

    /**
     * Whether ticking [tickedSetId] finishes its exercise, so that the next exercise may be offered: every set of
     * [sets] (the exercise's sets of the day) that counts is ticked, the ticked one counting as ticked whatever [sets]
     * says (a drop has no tick of its own, its set's tick stands for the chain), and no other set is still planned
     * (EFF-06: while planned sets are left the exercise is not finished).
     */
    fun finishesExercise(
        sets: List<WorkoutSet>,
        tickedSetId: Long,
    ): Boolean =
        SetCounting.counted(sets).all { it.isCompleted || it.id == tickedSetId } &&
            PlannedSets.planned(sets).none { it.id != tickedSetId }

    /**
     * The exercise to offer once [currentExerciseId] is done: the next one after it in [day] (the day's exercises in
     * workout order) that still has incomplete sets, wrapping around to the earlier ones. Null when no other
     * exercise has any. When the current exercise is not in [day] the search starts at the first one.
     */
    fun nextExerciseWithIncompleteSets(
        day: List<ExerciseProgress>,
        currentExerciseId: Long,
    ): Long? {
        val position = day.indexOfFirst { it.exerciseId == currentExerciseId }
        val following = day.drop(position + 1)
        val earlier = day.take(position.coerceAtLeast(0))
        return (following + earlier)
            .firstOrNull { it.exerciseId != currentExerciseId && it.progress.remaining > 0 }
            ?.exerciseId
    }
}
