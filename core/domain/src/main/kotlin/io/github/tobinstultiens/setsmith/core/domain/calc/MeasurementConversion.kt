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
import java.math.BigDecimal
import java.math.RoundingMode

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

    /**
     * Decimals a measurement value is shown and entered with. It matches the editor's number field,
     * which rounds half up to this many decimals and reports the rounded number back.
     */
    const val SHOWN_DECIMALS = 2

    /**
     * The value to store after an entry was edited, given the [original] stored value (null for a new
     * entry) and the [shown] value the editor reports.
     *
     * The editor shows [original] rounded to [SHOWN_DECIMALS] and reports that rounded number even when
     * the user did not touch it, so 82.4 kg opens as 181.66 lb. When [shown] equals the rounded
     * original, the value was not changed and [original] is kept exactly; converting 181.66 lb back
     * would store 82.40027 kg. Any other [shown] value is converted with [toStored].
     */
    fun storedAfterEdit(
        original: Double?,
        shown: Double,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): Double =
        if (original != null && rounded(toShown(original, unit, system)) == rounded(shown)) {
            original
        } else {
            toStored(shown, unit, system)
        }

    /**
     * [stored] as the user sees it: converted to the shown unit and rounded half up to [SHOWN_DECIMALS]. The body
     * tracker's goals and graphs (BDY-02) compare and plot these numbers, so what is decided is what is shown.
     */
    fun shownAtPrecision(
        stored: Double,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): BigDecimal = rounded(toShown(stored, unit, system))

    private fun rounded(value: Double): BigDecimal =
        BigDecimal.valueOf(value).setScale(SHOWN_DECIMALS, RoundingMode.HALF_UP)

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
