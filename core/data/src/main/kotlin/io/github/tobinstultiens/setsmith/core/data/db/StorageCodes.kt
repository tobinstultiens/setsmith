package io.github.tobinstultiens.setsmith.core.data.db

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
            SetType.DROP -> "DROP"
        }

    fun of(unit: ExerciseWeightUnit): String =
        when (unit) {
            ExerciseWeightUnit.APP_DEFAULT -> "app"
            ExerciseWeightUnit.KILOGRAMS -> "kg"
            ExerciseWeightUnit.POUNDS -> "lb"
        }

    fun exerciseType(code: String): ExerciseType = ExerciseType.entries.decode(code, ::of)

    fun exerciseWeightUnit(code: String): ExerciseWeightUnit = ExerciseWeightUnit.entries.decode(code, ::of)

    fun distanceUnit(code: String): DistanceUnit = DistanceUnit.entries.decode(code, ::of)

    fun setType(code: String): SetType = SetType.entries.decode(code, ::of)

    private inline fun <T> List<T>.decode(
        code: String,
        encode: (T) -> String,
    ): T = firstOrNull { encode(it) == code } ?: error("Unknown stored code '$code'")
}
