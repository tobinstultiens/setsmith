package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** One of the values a set can record. */
enum class SetField {
    WEIGHT,
    REPS,
    DISTANCE,
    TIME,
}

/**
 * What changing an exercise's type from [from] to [to] does to its logged sets: [affectedSets] sets lose a value
 * they have (one above zero in a field of [removedFields]), and [deletedSets] of them are deleted because nothing
 * above zero is left under [to]; [deletedComments] of those deleted sets have a comment, which goes with them.
 * [deletedGoals] of the exercise's goals (PRG-07) are deleted because their type does not apply to [to].
 * Counted at one moment; equal impacts mean the same change of the same history.
 */
data class TypeChangeImpact(
    val from: ExerciseType,
    val to: ExerciseType,
    val affectedSets: Int,
    val deletedSets: Int,
    val deletedComments: Int = 0,
    val deletedGoals: Int = 0,
) {
    /** The fields [from] records and [to] does not, in [SetField] order. */
    val removedFields: List<SetField> get() = TypeChangeRules.removedFields(from, to)

    /** Whether the change removes anything from the history or the goals, so the user has to confirm it first. */
    val needsConfirmation: Boolean get() = affectedSets > 0 || deletedGoals > 0
}

/**
 * What changing an exercise's type does to its history.
 *
 * - The fields removed are those the old type records and the new one does not ([removedFields]). They are set
 *   to zero on every set of the exercise (a removed distance also loses its unit), exactly as
 *   `SetValues.forType` stores a set of the new type.
 * - Fields the new type adds start empty (zero) on the old sets.
 * - A set that loses a value ([isAffected]) and is left with no value above zero under the new type
 *   ([isDeleted]) is deleted: it would be a set `SetValidation` refuses to store. Its comment goes with it, so the
 *   impact counts the deleted sets that have one. Sets that lose nothing are left as they are, even if they are
 *   empty already. Sets that are kept keep their comment, date, position and everything else.
 * - The exercise's goals whose type does not apply to the new type ([GoalType.appliesTo]) are deleted with the change
 *   ([TypeChangeImpact.deletedGoals]); the others stay as they are.
 * - Only a change that affects at least one set or deletes a goal asks for confirmation
 *   ([TypeChangeImpact.needsConfirmation]).
 */
object TypeChangeRules {
    /** The fields a set of [type] records, in [SetField] order. */
    fun fields(type: ExerciseType): List<SetField> =
        buildList {
            if (type.hasWeight) add(SetField.WEIGHT)
            if (type.hasReps) add(SetField.REPS)
            if (type.hasDistance) add(SetField.DISTANCE)
            if (type.hasTime) add(SetField.TIME)
        }

    /** The fields [from] records and [to] does not, in [SetField] order. */
    fun removedFields(
        from: ExerciseType,
        to: ExerciseType,
    ): List<SetField> = fields(from) - fields(to).toSet()

    /** Whether [values] has a value above zero in a field the change from [from] to [to] removes. */
    fun isAffected(
        values: SetValues,
        from: ExerciseType,
        to: ExerciseType,
    ): Boolean = removedFields(from, to).any { values.valueOf(it) > 0.0 }

    /** Whether the set with [values] is deleted by the change from [from] to [to]. */
    fun isDeleted(
        values: SetValues,
        from: ExerciseType,
        to: ExerciseType,
    ): Boolean = isAffected(values, from, to) && fields(to).none { values.valueOf(it) > 0.0 }

    /**
     * What the change from [from] to [to] does to the logged sets [history] and to the goals of the exercise, given as
     * their types [goalTypes] (one entry per goal).
     */
    fun impact(
        from: ExerciseType,
        to: ExerciseType,
        history: List<WorkoutSet>,
        goalTypes: List<GoalType> = emptyList(),
    ): TypeChangeImpact {
        val deleted = history.filter { isDeleted(SetValues.of(it), from, to) }
        return TypeChangeImpact(
            from = from,
            to = to,
            affectedSets = history.count { isAffected(SetValues.of(it), from, to) },
            deletedSets = deleted.size,
            deletedComments = deleted.count { it.comment.isNotEmpty() },
            deletedGoals = goalTypes.count { isGoalDeleted(it, to) },
        )
    }

    /** Whether a goal of [goalType] is deleted when its exercise's type becomes [to]: the type no longer applies. */
    fun isGoalDeleted(
        goalType: GoalType,
        to: ExerciseType,
    ): Boolean = !goalType.appliesTo(to)

    private fun SetValues.valueOf(field: SetField): Double =
        when (field) {
            SetField.WEIGHT -> weightKg
            SetField.REPS -> reps.toDouble()
            SetField.DISTANCE -> distanceMetres
            SetField.TIME -> durationSeconds.toDouble()
        }
}
