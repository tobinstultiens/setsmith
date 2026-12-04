package io.github.tobinstultiens.setsmith.core.data.db

import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementGoalRules
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementRules
import io.github.tobinstultiens.setsmith.core.domain.model.BuiltInMeasurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit

/**
 * The text stored for the body tracker's enum values, on the same terms as [StorageCodes]: written
 * out so a renamed constant cannot change what is stored, and a missing code is a compile error.
 * Changing an existing code needs a migration; `Migration1To2` writes these codes literally.
 */
internal object MeasurementStorageCodes {
    fun of(unit: MeasurementUnit): String =
        when (unit) {
            MeasurementUnit.SYSTEM_WEIGHT -> "weight"
            MeasurementUnit.SYSTEM_LENGTH -> "length"
            MeasurementUnit.KILOGRAMS -> "kg"
            MeasurementUnit.POUNDS -> "lb"
            MeasurementUnit.CENTIMETRES -> "cm"
            MeasurementUnit.INCHES -> "in"
            MeasurementUnit.PERCENT -> "%"
            MeasurementUnit.CUSTOM -> "custom"
        }

    fun of(builtIn: BuiltInMeasurement): String =
        when (builtIn) {
            BuiltInMeasurement.BODY_WEIGHT -> "BODY_WEIGHT"
            BuiltInMeasurement.BODY_FAT -> "BODY_FAT"
            BuiltInMeasurement.NECK -> "NECK"
            BuiltInMeasurement.SHOULDERS -> "SHOULDERS"
            BuiltInMeasurement.CHEST -> "CHEST"
            BuiltInMeasurement.UPPER_ARM -> "UPPER_ARM"
            BuiltInMeasurement.FOREARM -> "FOREARM"
            BuiltInMeasurement.WAIST -> "WAIST"
            BuiltInMeasurement.HIPS -> "HIPS"
            BuiltInMeasurement.THIGH -> "THIGH"
            BuiltInMeasurement.CALF -> "CALF"
        }

    /** The goal kind code of a measurement without a goal, the column's default (BDY-02, schema version 15). */
    const val NO_GOAL = "none"

    /**
     * The code of a goal's kind. Changing one needs a migration; `Migration14To15` writes [NO_GOAL] literally as the
     * column's default.
     */
    fun of(kind: MeasurementGoalKind): String =
        when (kind) {
            MeasurementGoalKind.NONE -> NO_GOAL
            MeasurementGoalKind.INCREASE -> "increase"
            MeasurementGoalKind.DECREASE -> "decrease"
            MeasurementGoalKind.SPECIFIC_VALUE -> "value"
        }

    /**
     * The goal stored as [code], [value] and [start]. A code this version does not know (a backup of a later version)
     * and a specific value without a valid number read as no goal instead of failing the whole list; a start value
     * that is not a valid entry value reads as none (the first entry then decides the side).
     */
    fun goal(
        code: String,
        value: Double?,
        start: Double?,
    ): MeasurementGoal =
        when (MeasurementGoalKind.entries.firstOrNull { of(it) == code }) {
            MeasurementGoalKind.INCREASE -> {
                MeasurementGoal.Increase
            }

            MeasurementGoalKind.DECREASE -> {
                MeasurementGoal.Decrease
            }

            MeasurementGoalKind.SPECIFIC_VALUE -> {
                value
                    ?.let { MeasurementGoal.SpecificValue(it, start?.takeIf(MeasurementRules::isValidEntryValue)) }
                    ?.takeIf(MeasurementGoalRules::isValid)
                    ?: MeasurementGoal.None
            }

            MeasurementGoalKind.NONE, null -> {
                MeasurementGoal.None
            }
        }

    fun measurementUnit(code: String): MeasurementUnit = MeasurementUnit.entries.decode(code, ::of)

    fun builtInMeasurement(code: String): BuiltInMeasurement = BuiltInMeasurement.entries.decode(code, ::of)

    private inline fun <T> List<T>.decode(
        code: String,
        encode: (T) -> String,
    ): T = firstOrNull { encode(it) == code } ?: error("Unknown stored code '$code'")
}
