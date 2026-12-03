package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * What deleting exercises from one day's workout removes (LOG-07): [exerciseCount] exercises with [setCount] sets
 * of that day, [commentCount] of which have a comment that goes with them. Counted by `WorkoutRemoval.of`.
 */
data class WorkoutExerciseRemoval(
    val exerciseCount: Int,
    val setCount: Int,
    val commentCount: Int,
)

/** The outcome of deleting exercises from a day's workout whose [WorkoutExerciseRemoval] the user confirmed. */
sealed interface WorkoutExerciseDeletion {
    /** The day's sets of the exercises were deleted; they were exactly [removed]. */
    data class Deleted(
        val removed: WorkoutExerciseRemoval,
    ) : WorkoutExerciseDeletion

    /** Nothing was deleted because the sets changed since they were counted; [current] is what they are now. */
    data class Changed(
        val current: WorkoutExerciseRemoval,
    ) : WorkoutExerciseDeletion
}
