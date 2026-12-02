package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit.CENTIMETRES
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit.CUSTOM
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit.INCHES
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit.KILOGRAMS
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit.PERCENT
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit.POUNDS
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit.SYSTEM_LENGTH
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit.SYSTEM_WEIGHT
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * Converts body measurement values between the stored unit (kilograms, centimetres, or as entered)
 * and the unit they are shown in. The arithmetic is [UnitConverter]'s.
 */
object MeasurementConversion {
    /**
     * The concrete unit a value of [unit] is shown in: the system units resolve to kilograms or
     * pounds and centimetres or inches; every other unit is shown as it is.
     */
    fun shownUnit(
        unit: MeasurementUnit,
        system: UnitSystem,
    ): MeasurementUnit =
        when (unit) {
            SYSTEM_WEIGHT -> if (system == UnitSystem.IMPERIAL) POUNDS else KILOGRAMS
            SYSTEM_LENGTH -> if (system == UnitSystem.IMPERIAL) INCHES else CENTIMETRES
            else -> unit
        }

    /** [stored] (in the stored unit) converted to the unit it is shown in. */
    fun toShown(
        stored: Double,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): Double =
        when (shownUnit(unit, system)) {
            POUNDS -> UnitConverter.kilogramsToPounds(stored)
            INCHES -> UnitConverter.centimetresToInches(stored)
            KILOGRAMS, CENTIMETRES, PERCENT, CUSTOM, SYSTEM_WEIGHT, SYSTEM_LENGTH -> stored
        }

    /** [shown] (as the user entered it) converted to the stored unit. */
    fun toStored(
        shown: Double,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): Double =
        when (shownUnit(unit, system)) {
            POUNDS -> UnitConverter.poundsToKilograms(shown)
            INCHES -> UnitConverter.inchesToCentimetres(shown)
            KILOGRAMS, CENTIMETRES, PERCENT, CUSTOM, SYSTEM_WEIGHT, SYSTEM_LENGTH -> shown
        }
}
