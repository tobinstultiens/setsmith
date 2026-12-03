package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * Which exercises the exercise picker offers: all of them, or only those of [type]; never the exercise
 * [excludedId]. The default offers everything.
 */
data class ExerciseFilter(
    val type: ExerciseType? = null,
    val excludedId: Long? = null,
) {
    fun accepts(exercise: Exercise): Boolean = (type == null || exercise.type == type) && exercise.id != excludedId

    /** [exercises] without those this filter does not offer, in their order. */
    fun apply(exercises: List<Exercise>): List<Exercise> = exercises.filter(::accepts)

    val isLimited: Boolean get() = type != null || excludedId != null
}

/** Where the set [setId] goes when its exercise is replaced on its day: its new [order] and [exercisePosition]. */
data class SetMove(
    val setId: Long,
    val order: Int,
    val exercisePosition: Int,
)

/**
 * Replacing an exercise in one day's workout (LOG-07): the day's sets of the replaced exercise become sets of the
 * replacement, with their values, comments, ticks and order. Other days are not touched. Stored kilograms are not
 * converted when the two exercises have different weight units; the numbers are then shown in the replacement's
 * unit, as every weight is (`WeightUnitRules.resolve`).
 */
object ExerciseReplacement {
    /** Whether [replacement] may replace [replaced]: an exercise of the same type (an owner decision), not itself. */
    fun isAllowed(
        replaced: Exercise,
        replacement: Exercise,
    ): Boolean = replaced.id != replacement.id && replaced.type == replacement.type

    /** The exercises the picker offers to replace [replaced] with: those [isAllowed] allows. */
    fun candidates(replaced: Exercise): ExerciseFilter = ExerciseFilter(type = replaced.type, excludedId = replaced.id)

    /**
     * Where the sets of [replacedId] among one day's [daySets] go when [replacementId] replaces it.
     *
     * - The replacement has no sets that day: the sets keep their order and take the replaced exercise's place in
     *   the day (its position).
     * - The replacement already has sets that day: the moved sets follow them, in their order (numbered on from the
     *   replacement's last set), and the replacement keeps its own place in the day.
     *
     * Empty when the replaced exercise has no sets that day or both ids are the same.
     */
    fun moves(
        daySets: List<WorkoutSet>,
        replacedId: Long,
        replacementId: Long,
    ): List<SetMove> {
        if (replacedId == replacementId) return emptyList()
        val moved = daySets.filter { it.exerciseId == replacedId }.sortedWith(compareBy({ it.order }, { it.id }))
        val existing = daySets.filter { it.exerciseId == replacementId }
        val last = existing.maxOfOrNull { it.order }
        val position = WorkoutOrder.positionForNewSet(daySets, replacementId)
        return moved.mapIndexed { index, set ->
            if (last == null) {
                SetMove(set.id, set.order, set.exercisePosition)
            } else {
                SetMove(set.id, last + index + 1, position)
            }
        }
    }
}
