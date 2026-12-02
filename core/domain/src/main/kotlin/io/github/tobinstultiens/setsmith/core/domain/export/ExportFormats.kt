package io.github.tobinstultiens.setsmith.core.domain.export

import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime

/**
 * How values are written in an export file. Nothing here depends on the device's locale: numbers use a
 * decimal point and ASCII digits, dates are ISO.
 */
object ExportFormats {
    /** [value] rounded half up to [decimals] and written without trailing zeros: `81.5`, `80`, `0`. */
    fun number(
        value: Double,
        decimals: Int,
    ): String {
        val rounded = BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP)
        return if (rounded.signum() == 0) "0" else rounded.stripTrailingZeros().toPlainString()
    }

    /** `2026-12-02`. */
    fun date(date: LocalDate): String = date.toString()

    /** A body entry's time of day: `07:05`. */
    fun clock(time: LocalTime): String = "${two(time.hour)}:${two(time.minute)}"

    /** A set's duration: `h:mm:ss`, the hours not limited to a day, so 26 h 5 min 9 s is `26:05:09`. */
    fun duration(totalSeconds: Long): String {
        val parts = Durations.split(totalSeconds)
        return "${parts.hours}:${two(parts.minutes)}:${two(parts.seconds)}"
    }

    fun weightUnit(system: UnitSystem): String =
        when (system) {
            UnitSystem.METRIC -> "kg"
            UnitSystem.IMPERIAL -> "lb"
        }

    fun distanceUnit(unit: DistanceUnit): String =
        when (unit) {
            DistanceUnit.METRES -> "m"
            DistanceUnit.KILOMETRES -> "km"
            DistanceUnit.MILES -> "mi"
            DistanceUnit.FEET -> "ft"
        }

    /**
     * The unit text of a body value shown in [shown], which is a concrete unit (see `MeasurementConversion.shownUnit`);
     * [customUnit] is the user's text for [MeasurementUnit.CUSTOM].
     */
    fun measurementUnit(
        shown: MeasurementUnit,
        customUnit: String,
    ): String =
        when (shown) {
            MeasurementUnit.KILOGRAMS, MeasurementUnit.SYSTEM_WEIGHT -> "kg"
            MeasurementUnit.POUNDS -> "lb"
            MeasurementUnit.CENTIMETRES, MeasurementUnit.SYSTEM_LENGTH -> "cm"
            MeasurementUnit.INCHES -> "in"
            MeasurementUnit.PERCENT -> "%"
            MeasurementUnit.CUSTOM -> customUnit
        }

    /** The set type's name as text, such as `Normal`; a type of several words reads `Drop set`. */
    fun setType(type: SetType): String =
        type.name
            .lowercase()
            .replace('_', ' ')
            .replaceFirstChar { it.uppercase() }

    private fun two(value: Int): String = value.toString().padStart(2, '0')
}
