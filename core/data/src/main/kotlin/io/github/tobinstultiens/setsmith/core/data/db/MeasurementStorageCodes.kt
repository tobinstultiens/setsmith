package io.github.tobinstultiens.setsmith.core.data.db

import io.github.tobinstultiens.setsmith.core.domain.model.BuiltInMeasurement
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

    fun measurementUnit(code: String): MeasurementUnit = MeasurementUnit.entries.decode(code, ::of)

    fun builtInMeasurement(code: String): BuiltInMeasurement = BuiltInMeasurement.entries.decode(code, ::of)

    private inline fun <T> List<T>.decode(
        code: String,
        encode: (T) -> String,
    ): T = firstOrNull { encode(it) == code } ?: error("Unknown stored code '$code'")
}
