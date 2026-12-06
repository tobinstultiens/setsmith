package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * The planned drops of a set on the training screen (EFF-04; `docs/calculations.md`, "Logging a routine day"): which
 * one the form's drop state takes next, and whether a set has any, so the rest timer and a superset's jump wait.
 */
object PlannedDropChains {
    /**
     * The planned drop the form's drop state takes next (EFF-04) after the set [setId] of [exerciseDay] (a set, or one
     * of its drops) was saved: the first drop of that set's chain that is still planned, in the order they were added;
     * null when none is left, or while the set itself is still planned (a set is done before its drops).
     */
    fun nextPlannedDrop(
        exerciseDay: List<WorkoutSet>,
        setId: Long,
    ): WorkoutSet? {
        val byId = exerciseDay.associateBy { it.id }
        val set = byId[setId] ?: return null
        val headId = if (DropChains.isChained(set, byId)) set.parentSetId else set.id
        return DropChains
            .chains(exerciseDay)
            .firstOrNull { it.set.id == headId && !it.set.isPlanned }
            ?.drops
            ?.firstOrNull { it.isPlanned && it.id != setId }
    }

    /**
     * Whether the planned set [setId] of [exerciseDay] has planned drops under it (EFF-04): once it is done its planned
     * drops come next, so the rest timer and a superset's jump wait for them.
     */
    fun hasPlannedDrops(
        exerciseDay: List<WorkoutSet>,
        setId: Long,
    ): Boolean =
        DropChains
            .chains(exerciseDay)
            .firstOrNull { it.set.id == setId }
            ?.drops
            .orEmpty()
            .any { it.isPlanned }
}
