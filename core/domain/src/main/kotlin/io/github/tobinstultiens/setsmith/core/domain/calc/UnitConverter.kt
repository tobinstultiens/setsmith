package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.math.BigDecimal
import java.math.RoundingMode

/** Converts the stored kilograms and metres to the units shown to the user, and back. */
object UnitConverter {
    private const val POUNDS_PER_KILOGRAM = 2.20462262185
    private const val METRES_PER_KILOMETRE = 1000.0
    private const val METRES_PER_MILE = 1609.344
    private const val METRES_PER_FOOT = 0.3048
    private const val CENTIMETRES_PER_INCH = 2.54

    /** Decimals of a weight shown to the user; also the most the number stepper accepts. */
    const val DISPLAY_DECIMALS = 2

    /** Decimals of a weight stored in kilograms; at least two more than the display, so conversion never drifts. */
    const val STORED_DECIMALS = 4

    fun kilogramsToPounds(kilograms: Double): Double = kilograms * POUNDS_PER_KILOGRAM

    fun poundsToKilograms(pounds: Double): Double = pounds / POUNDS_PER_KILOGRAM

    /** Body measurement lengths are stored in centimetres. */
    fun centimetresToInches(centimetres: Double): Double = centimetres / CENTIMETRES_PER_INCH

    fun inchesToCentimetres(inches: Double): Double = inches * CENTIMETRES_PER_INCH

    /**
     * The weight to show for a stored [kilograms] value in [system]: pounds or kilograms, rounded to
     * [DISPLAY_DECIMALS] decimals. See `docs/calculations.md` for why this round-trips with [toStoredKilograms].
     */
    fun toDisplayWeight(
        kilograms: Double,
        system: UnitSystem,
    ): Double =
        when (system) {
            UnitSystem.METRIC -> kilograms
            UnitSystem.IMPERIAL -> kilogramsToPounds(kilograms)
        }.roundedTo(DISPLAY_DECIMALS)

    /**
     * The kilograms to store for a [displayed] weight the user entered in [system], rounded to
     * [STORED_DECIMALS] decimals so stored values are clean numbers.
     */
    fun toStoredKilograms(
        displayed: Double,
        system: UnitSystem,
    ): Double =
        when (system) {
            UnitSystem.METRIC -> displayed
            UnitSystem.IMPERIAL -> poundsToKilograms(displayed)
        }.roundedTo(STORED_DECIMALS)

    /**
     * The kilograms to store when the user saves a set whose weight field shows [displayed]: [currentKg] itself
     * when [displayed] is still what [currentKg] shows (so saving an edit of something else never moves the
     * stored value), otherwise [toStoredKilograms] of [displayed].
     */
    fun storedAfterEdit(
        currentKg: Double,
        displayed: Double,
        system: UnitSystem,
    ): Double =
        if (toDisplayWeight(currentKg, system) == displayed) currentKg else toStoredKilograms(displayed, system)

    private fun Double.roundedTo(decimals: Int): Double =
        BigDecimal.valueOf(this).setScale(decimals, RoundingMode.HALF_UP).toDouble()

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
