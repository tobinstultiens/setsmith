package io.github.tobinstultiens.setsmith.core.domain.calc

/**
 * The number of sets an exercise list shows beside an exercise's name: how many sets it has that day, or with "Mark
 * sets complete" on how many of them are ticked off. The screens turn it into words (with plurals); the numbers are
 * decided here, once.
 */
sealed interface SetCount {
    /** All sets of the exercise that day: "3 sets". */
    data class Total(
        val sets: Int,
    ) : SetCount

    /** [progress] of the exercise's sets ticked off: "2/3". */
    data class CompletedOfTotal(
        val progress: CompletionProgress,
    ) : SetCount

    companion object {
        /** What to show for an exercise whose sets are [progress], with "Mark sets complete" [markSetsComplete]. */
        fun of(
            progress: CompletionProgress,
            markSetsComplete: Boolean,
        ): SetCount = if (markSetsComplete) CompletedOfTotal(progress) else Total(progress.total)
    }
}
