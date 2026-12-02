package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** Why a set cannot be saved. */
enum class SetError {
    /** Every value the exercise records is zero or empty. */
    EMPTY,

    /** A value is below zero. */
    NEGATIVE,
}

/** The rule for which sets may be stored. */
object SetValidation {
    /**
     * A set needs at least one value above zero among those [type] records, and none below zero.
     * Zero weight with reps is therefore fine (bodyweight work), but zero weight and zero reps is not.
     * Values the type does not record are ignored.
     */
    fun validate(
        type: ExerciseType,
        set: WorkoutSet,
    ): SetError? {
        val recorded =
            buildList {
                if (type.hasWeight) add(set.weightKg)
                if (type.hasReps) add(set.reps.toDouble())
                if (type.hasDistance) add(set.distanceMetres)
                if (type.hasTime) add(set.durationSeconds.toDouble())
            }
        return when {
            recorded.any { it < 0.0 } -> SetError.NEGATIVE
            recorded.none { it > 0.0 } -> SetError.EMPTY
            else -> null
        }
    }
}
