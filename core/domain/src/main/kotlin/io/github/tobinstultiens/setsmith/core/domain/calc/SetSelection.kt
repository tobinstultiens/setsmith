package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown

/**
 * A set together with its 1-based position among the sets of its exercise that day. With drops (EFF-01) a set and its
 * drops share one number ([DropChains.numbered]): [isDrop] marks a drop shown under its set, whose [number] is that
 * set's ("drop of set 3"). A drop whose set is missing counts as a set of its own and is not marked.
 */
data class NumberedSet(
    val number: Int,
    val set: WorkoutSet,
    val isDrop: Boolean = false,
)

/** Chooses which of an exercise's sets the home screen lists. */
object SetSelection {
    /**
     * The sets of one exercise on one day ([sets]) to show under [options]: all of them, or the first or last
     * [HomeDisplayOptions.maxSets]. They are numbered as sets are counted ([DropChains.numbered]): a set with its
     * drops is one set, its drops are shown under it and never without it. Numbers refer to the position among all
     * sets, so the last three of ten are numbered 8, 9 and 10.
     */
    fun select(
        sets: List<WorkoutSet>,
        options: HomeDisplayOptions,
    ): List<NumberedSet> {
        val numbered = DropChains.numbered(sets)
        val max = options.maxSets ?: return numbered
        val count = numbered.lastOrNull()?.number ?: 0
        return when (options.setsShown) {
            SetsShown.FIRST -> numbered.filter { it.number <= max }
            SetsShown.LAST -> numbered.filter { it.number > count - max }
        }
    }
}
