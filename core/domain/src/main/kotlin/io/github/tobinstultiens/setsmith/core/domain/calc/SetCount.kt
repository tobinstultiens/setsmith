package io.github.tobinstultiens.setsmith.core.domain.calc

/**
 * The number of sets an exercise list shows beside an exercise's name: how many sets it has that day, or with "Mark
 * sets complete" on how many of them are ticked off. The screens turn it into words (with plurals); the numbers are
 * decided here, once. Done sets are counted; the planned ones (EFF-06) are named beside them: "2 sets, 1 planned".
 */
sealed interface SetCount {
    /** How many planned sets are named beside the count, a set with its drops once; 0 names none. */
    val planned: Int

    /** All done sets of the exercise that day, and the planned ones beside them: "3 sets", "2 sets, 1 planned". */
    data class Total(
        val sets: Int,
        override val planned: Int = 0,
    ) : SetCount

    /** [progress] of the exercise's done sets ticked off, and its planned sets beside it: "2/3", "1/2, 1 planned". */
    data class CompletedOfTotal(
        val progress: CompletionProgress,
    ) : SetCount {
        override val planned: Int get() = progress.planned
    }

    companion object {
        /** What to show for an exercise whose sets are [progress], with "Mark sets complete" [markSetsComplete]. */
        fun of(
            progress: CompletionProgress,
            markSetsComplete: Boolean,
        ): SetCount = if (markSetsComplete) CompletedOfTotal(progress) else Total(progress.total, progress.planned)
    }
}
