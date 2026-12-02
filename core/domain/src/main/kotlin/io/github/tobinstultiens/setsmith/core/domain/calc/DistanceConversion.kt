package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit

/**
 * Distances are stored in metres and shown in the unit they were entered in. The rounding rules mirror the
 * weight rules of [UnitConverter]; `docs/calculations.md` explains why entering and showing round-trip.
 */
object DistanceConversion {
    /**
     * The distance to show for [metres] in [unit], rounded to [UnitConverter.DISPLAY_DECIMALS] decimals.
     */
    fun toDisplay(
        metres: Double,
        unit: DistanceUnit,
    ): Double = UnitConverter.metresTo(metres, unit).roundedTo(UnitConverter.DISPLAY_DECIMALS)

    /**
     * The metres to store for a [displayed] distance the user entered in [unit], rounded to
     * [UnitConverter.STORED_DECIMALS] decimals.
     */
    fun toStoredMetres(
        displayed: Double,
        unit: DistanceUnit,
    ): Double = UnitConverter.toMetres(displayed, unit).roundedTo(UnitConverter.STORED_DECIMALS)

    /**
     * The metres to store when the user saves a set whose distance field shows [displayed] in [unit]:
     * [currentMetres] itself when [displayed] is still what [currentMetres] shows, otherwise [toStoredMetres].
     */
    fun storedAfterEdit(
        currentMetres: Double,
        displayed: Double,
        unit: DistanceUnit,
    ): Double = if (toDisplay(currentMetres, unit) == displayed) currentMetres else toStoredMetres(displayed, unit)
}
