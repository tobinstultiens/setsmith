package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * What deleting an exercise removes along with the exercise itself: its [setCount] logged sets, and its places in
 * the days of [routineCount] routines (it is taken out of every routine that has it), and its [goalCount] goals.
 */
data class ExerciseContents(
    val setCount: Int,
    val routineCount: Int = 0,
    val goalCount: Int = 0,
)

/** The outcome of deleting an exercise whose contents the user confirmed. */
sealed interface ExerciseDeletion {
    /** The exercise and its sets were deleted; exactly [removed] was removed. */
    data class Deleted(
        val removed: ExerciseContents,
    ) : ExerciseDeletion

    /**
     * Nothing was deleted because the exercise no longer holds what the user confirmed; [current] is what it
     * holds now and has to be confirmed instead.
     */
    data class Changed(
        val current: ExerciseContents,
    ) : ExerciseDeletion

    /** Nothing was deleted because the exercise does not exist (any more). */
    data object NotFound : ExerciseDeletion
}
