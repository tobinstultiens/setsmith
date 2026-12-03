package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Superset

/**
 * "Jump between exercises" (LOG-11): after a new set of a member of a superset is saved on the Track tab, the training
 * screen shows the next member of the superset, and the first again after the last. It applies to saving a new set
 * only: updating, deleting or ticking a set never jumps. See `docs/calculations.md`, "Supersets".
 */
object SupersetJump {
    /**
     * The exercise to show after a new set of [exerciseId] was saved on a day whose supersets are [supersets]: the
     * member after it in its superset (in the day's order), the first after the last. Null when the exercise is in
     * no superset or its superset has the option off. The next member is shown whatever its sets are (none ticked,
     * all ticked, fewer than the others): the order is the superset's, not the sets'.
     */
    fun next(
        supersets: Collection<Superset>,
        exerciseId: Long,
    ): Long? {
        val superset = SupersetRules.supersetOf(supersets, exerciseId) ?: return null
        if (!superset.jumpBetweenExercises) return null
        val members = superset.exerciseIds
        return members[(members.indexOf(exerciseId) + 1) % members.size].takeIf { it != exerciseId }
    }
}
