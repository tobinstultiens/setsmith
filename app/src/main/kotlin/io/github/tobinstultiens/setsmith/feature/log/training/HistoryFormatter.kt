package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.shared.UnitLabels
import java.text.NumberFormat
import java.util.Locale

/**
 * Formats the numbers of the History tab: totals, details, speed and pace. Weights in the weight unit of
 * [unitSystem] (2 decimals at most), distances in the unit given, times as `m:ss` or `h:mm:ss`.
 */
class HistoryFormatter(
    private val unitSystem: UnitSystem,
    private val locale: Locale,
    private val labels: UnitLabels,
) {
    private val numberFormat =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 2
            isGroupingUsed = false
        }

    private val groupedFormat =
        NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }

    /** A number with up to two decimals in the locale's format. */
    fun number(value: Double): String = numberFormat.format(value)

    /** [kilograms] in the unit system's weight unit, such as `1135 kg` or `2502.31 lb`. */
    fun weight(kilograms: Double): String {
        val label = if (unitSystem == UnitSystem.METRIC) labels.kilograms else labels.pounds
        return "${number(UnitConverter.toDisplayWeight(kilograms, unitSystem))} $label"
    }

    /** Like [weight], with the locale's thousands separator, for the one-line summary of a day: `1,817.5 kg`. */
    fun groupedWeight(kilograms: Double): String {
        val label = if (unitSystem == UnitSystem.METRIC) labels.kilograms else labels.pounds
        return "${groupedFormat.format(UnitConverter.toDisplayWeight(kilograms, unitSystem))} $label"
    }

    /** [metres] in [unit], such as `6.61 km`. */
    fun distance(
        metres: Double,
        unit: DistanceUnit,
    ): String {
        val label =
            when (unit) {
                DistanceUnit.METRES -> labels.metres
                DistanceUnit.KILOMETRES -> labels.kilometres
                DistanceUnit.MILES -> labels.miles
                DistanceUnit.FEET -> labels.feet
            }
        return "${number(UnitConverter.metresTo(metres, unit))} $label"
    }

    /** [seconds] as `25:00`, or `1:02:03` from one hour. */
    fun duration(seconds: Long): String {
        val (hours, minutes, secs) = Durations.split(seconds)
        val pattern = if (hours > 0) "%d:%02d:%02d" else "%d:%02d"
        return if (hours > 0) pattern.format(locale, hours, minutes, secs) else pattern.format(locale, minutes, secs)
    }

    /** A pace of [seconds] per kilometre or mile as `m:ss`; the minutes may exceed 59. */
    fun pace(seconds: Int): String =
        "%d:%02d".format(
            locale,
            seconds / Durations.SECONDS_PER_MINUTE,
            seconds % Durations.SECONDS_PER_MINUTE,
        )
}
