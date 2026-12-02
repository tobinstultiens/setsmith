package io.github.tobinstultiens.setsmith.core.domain.model

import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * The unit of a [Measurement]. Weights are always stored in kilograms and lengths in centimetres;
 * the unit says how a value is entered and shown. Percentages and custom units are stored as entered.
 *
 * The built-in measurements use [SYSTEM_WEIGHT] and [SYSTEM_LENGTH], which follow the app's
 * [UnitSystem]. A measurement the user adds has the fixed unit the user chose from [customChoices].
 */
enum class MeasurementUnit {
    /** Kilograms or pounds, following the unit system. */
    SYSTEM_WEIGHT,

    /** Centimetres or inches, following the unit system. */
    SYSTEM_LENGTH,
    KILOGRAMS,
    POUNDS,
    CENTIMETRES,
    INCHES,
    PERCENT,

    /** A unit the user names; the text is [Measurement.customUnit]. */
    CUSTOM,
    ;

    companion object {
        /** The units offered when the user adds a measurement, in the order they are offered. */
        val customChoices: List<MeasurementUnit> = listOf(KILOGRAMS, POUNDS, CENTIMETRES, INCHES, PERCENT, CUSTOM)
    }
}
