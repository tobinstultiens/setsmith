package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit

/** Converts the stored kilograms and metres to the units shown to the user, and back. */
object UnitConverter {
    private const val POUNDS_PER_KILOGRAM = 2.20462262185
    private const val METRES_PER_KILOMETRE = 1000.0
    private const val METRES_PER_MILE = 1609.344
    private const val METRES_PER_FOOT = 0.3048
    private const val CENTIMETRES_PER_INCH = 2.54

    fun kilogramsToPounds(kilograms: Double): Double = kilograms * POUNDS_PER_KILOGRAM

    fun poundsToKilograms(pounds: Double): Double = pounds / POUNDS_PER_KILOGRAM

    /** Body measurement lengths are stored in centimetres. */
    fun centimetresToInches(centimetres: Double): Double = centimetres / CENTIMETRES_PER_INCH

    fun inchesToCentimetres(inches: Double): Double = inches * CENTIMETRES_PER_INCH

    /** [metres] expressed in [unit]. */
    fun metresTo(
        metres: Double,
        unit: DistanceUnit,
    ): Double =
        when (unit) {
            DistanceUnit.METRES -> metres
            DistanceUnit.KILOMETRES -> metres / METRES_PER_KILOMETRE
            DistanceUnit.MILES -> metres / METRES_PER_MILE
            DistanceUnit.FEET -> metres / METRES_PER_FOOT
        }

    /** [value] given in [unit], expressed in metres. */
    fun toMetres(
        value: Double,
        unit: DistanceUnit,
    ): Double =
        when (unit) {
            DistanceUnit.METRES -> value
            DistanceUnit.KILOMETRES -> value * METRES_PER_KILOMETRE
            DistanceUnit.MILES -> value * METRES_PER_MILE
            DistanceUnit.FEET -> value * METRES_PER_FOOT
        }
}
