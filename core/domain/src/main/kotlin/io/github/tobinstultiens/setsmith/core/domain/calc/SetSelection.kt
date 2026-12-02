package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown

/** A set together with its 1-based position among all sets of its exercise that day. */
data class NumberedSet(
    val number: Int,
    val set: WorkoutSet,
)

/** Chooses which of an exercise's sets the home screen lists. */
object SetSelection {
    /**
     * The sets of one exercise ([sets] in workout order) to show under [options]: all of them, or the first or
     * last [HomeDisplayOptions.maxSets]. Numbers refer to the position among all sets, so the last three of
     * ten are numbered 8, 9 and 10.
     */
    fun select(
        sets: List<WorkoutSet>,
        options: HomeDisplayOptions,
    ): List<NumberedSet> {
        val numbered = sets.mapIndexed { index, set -> NumberedSet(index + 1, set) }
        val max = options.maxSets ?: return numbered
        return when (options.setsShown) {
            SetsShown.FIRST -> numbered.take(max)
            SetsShown.LAST -> numbered.takeLast(max)
        }
    }
}
