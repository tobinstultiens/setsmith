package io.github.tobinstultiens.setsmith.core.ui.format

import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.text.NumberFormat
import java.util.Locale

/**
 * The short unit names used for the values of a set, taken from string resources by the caller. [reps] is the plural
 * ("reps"), [rep] the unit of exactly one ("rep").
 */
data class UnitLabels(
    val kilograms: String,
    val pounds: String,
    val metres: String,
    val kilometres: String,
    val miles: String,
    val feet: String,
    val reps: String,
    val rep: String = reps,
)

/**
 * The text of one value of a set, with its unit apart from its number: the pieces both the running text of a row
 * (`SetFormatter` in `:app`, "80 kg × 8") and the set columns ([SetColumnFormatter]) are built from, so a weight,
 * a distance or a time is written the same way everywhere. Weights are shown in the [unitSystem]'s weight unit,
 * distances in the unit they were entered in; numbers have at most two decimals, the [locale]'s separator and no
 * grouping.
 */
class SetValueFormat(
    private val unitSystem: UnitSystem,
    private val locale: Locale,
    private val labels: UnitLabels,
) {
    private val numberFormat =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 2
            isGroupingUsed = false
        }

    /** The unit of weights: kg or lb. */
    val weightUnit: String get() = if (unitSystem == UnitSystem.METRIC) labels.kilograms else labels.pounds

    /** The unit of a rep count that is not shown with its number (a field's suffix): `reps`. */
    val repsUnit: String get() = labels.reps

    /** The unit of [count] reps: `rep` for one, `reps` otherwise; the one place that decides it. */
    fun repsUnit(count: Int): String = if (count == 1) labels.rep else labels.reps

    /** A weight in kilograms as a number in the weight unit of the unit system: `82.5`. */
    fun weightNumber(kilograms: Double): String =
        numberFormat.format(UnitConverter.toDisplayWeight(kilograms, unitSystem))

    /** [metres] as a number in [unit]: `5`. */
    fun distanceNumber(
        metres: Double,
        unit: DistanceUnit,
    ): String = numberFormat.format(UnitConverter.metresTo(metres, unit))

    /** The unit name of [unit]. */
    fun distanceUnit(unit: DistanceUnit): String =
        when (unit) {
            DistanceUnit.METRES -> labels.metres
            DistanceUnit.KILOMETRES -> labels.kilometres
            DistanceUnit.MILES -> labels.miles
            DistanceUnit.FEET -> labels.feet
        }

    /** A duration as `25:00`, or `1:05:30` from one hour on. */
    fun time(seconds: Long): String {
        val (hours, minutes, secs) = Durations.split(seconds)
        return when {
            hours > 0 -> "%d:%02d:%02d".format(locale, hours, minutes, secs)
            else -> "%d:%02d".format(locale, minutes, secs)
        }
    }
}
