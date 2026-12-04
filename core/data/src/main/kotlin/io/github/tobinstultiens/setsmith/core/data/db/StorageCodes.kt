package io.github.tobinstultiens.setsmith.core.data.db

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetType

/**
 * The text stored for each enum value. The codes are written out instead of using
 * `Enum.name`, so renaming a constant in the domain cannot silently change what is
 * stored, and a missing code for a new constant is a compile error.
 * Changing an existing code needs a migration.
 */
internal object StorageCodes {
    fun of(type: ExerciseType): String =
        when (type) {
            ExerciseType.WEIGHT_AND_REPS -> "WEIGHT_AND_REPS"
            ExerciseType.DISTANCE_AND_TIME -> "DISTANCE_AND_TIME"
            ExerciseType.WEIGHT_AND_DISTANCE -> "WEIGHT_AND_DISTANCE"
            ExerciseType.WEIGHT_AND_TIME -> "WEIGHT_AND_TIME"
            ExerciseType.REPS_AND_DISTANCE -> "REPS_AND_DISTANCE"
            ExerciseType.REPS_AND_TIME -> "REPS_AND_TIME"
            ExerciseType.WEIGHT -> "WEIGHT"
            ExerciseType.REPS -> "REPS"
            ExerciseType.DISTANCE -> "DISTANCE"
            ExerciseType.TIME -> "TIME"
        }

    fun of(unit: DistanceUnit): String =
        when (unit) {
            DistanceUnit.METRES -> "m"
            DistanceUnit.KILOMETRES -> "km"
            DistanceUnit.MILES -> "mi"
            DistanceUnit.FEET -> "ft"
        }

    fun of(type: SetType): String =
        when (type) {
            SetType.NORMAL -> "NORMAL"
        }

    fun of(unit: ExerciseWeightUnit): String =
        when (unit) {
            ExerciseWeightUnit.APP_DEFAULT -> "app"
            ExerciseWeightUnit.KILOGRAMS -> "kg"
            ExerciseWeightUnit.POUNDS -> "lb"
        }

    fun of(type: GoalType): String =
        when (type) {
            GoalType.ESTIMATED_ONE_REP_MAX -> "ESTIMATED_ONE_REP_MAX"
            GoalType.MAX_WEIGHT -> "MAX_WEIGHT"
            GoalType.MAX_SET_VOLUME -> "MAX_SET_VOLUME"
            GoalType.WORKOUT_VOLUME -> "WORKOUT_VOLUME"
            GoalType.WORKOUT_REPS -> "WORKOUT_REPS"
            GoalType.MAX_WORKOUT_DISTANCE -> "MAX_WORKOUT_DISTANCE"
            GoalType.MAX_WORKOUT_TIME -> "MAX_WORKOUT_TIME"
        }

    /**
     * The goal type stored as [code], or null for a code this version does not know (a backup of a later version):
     * such a goal is left out of the list and left alone by every write, instead of failing the whole list.
     */
    fun goalTypeOrNull(code: String): GoalType? = GoalType.entries.firstOrNull { of(it) == code }

    fun exerciseType(code: String): ExerciseType = ExerciseType.entries.decode(code, ::of)

    fun exerciseWeightUnit(code: String): ExerciseWeightUnit = ExerciseWeightUnit.entries.decode(code, ::of)

    fun distanceUnit(code: String): DistanceUnit = DistanceUnit.entries.decode(code, ::of)

    fun setType(code: String): SetType = SetType.entries.decode(code, ::of)

    private inline fun <T> List<T>.decode(
        code: String,
        encode: (T) -> String,
    ): T = firstOrNull { encode(it) == code } ?: error("Unknown stored code '$code'")
}
