package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * Deleting exercises from one day's workout (LOG-07) removes only that day's sets of those exercises, with their
 * comments; other days, the exercises themselves and the day's workout comment stay. The confirmation states what
 * [of] counts, and the delete counts again in its transaction and removes nothing unless the counts still match.
 */
object WorkoutRemoval {
    /** What deleting [exerciseIds] from the day whose sets are [daySets] would remove. */
    fun of(
        daySets: List<WorkoutSet>,
        exerciseIds: Collection<Long>,
    ): WorkoutExerciseRemoval {
        val ids = exerciseIds.toSet()
        val removed = daySets.filter { it.exerciseId in ids }
        return WorkoutExerciseRemoval(
            exerciseCount = removed.map { it.exerciseId }.distinct().size,
            // Planned sets go too, but count nowhere; a set with its drops is one set (SetCounting).
            setCount = SetCounting.count(removed),
            commentCount = removed.count { it.comment.isNotEmpty() },
        )
    }
}
