package io.github.tobinstultiens.setsmith.feature.progress.analysis

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownFigures
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/**
 * Turns the numbers and dates of the analysis into text: whole numbers with the locale's grouping, percentages with
 * one decimal, volume in the app's weight unit (whole kilograms or pounds), durations as `h:mm:ss`, and dates in the
 * locale's formats. Everything user-visible comes from string resources.
 */
internal class AnalysisFormatter(
    internal val resources: Resources,
    internal val locale: Locale,
    private val system: UnitSystem,
) {
    private val integers =
        NumberFormat.getIntegerInstance(locale).apply { roundingMode = RoundingMode.HALF_UP }
    private val percents =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 1
            roundingMode = RoundingMode.HALF_UP
        }
    internal val mediumDateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    internal val shortDateFormat =
        DateTimeFormatter.ofPattern(
            DateFormat.getBestDateTimePattern(locale, "MMMd"),
            locale,
        )
    internal val monthYearFormat =
        DateTimeFormatter.ofPattern(
            DateFormat.getBestDateTimePattern(locale, "yMMMM"),
            locale,
        )

    fun count(value: Int): String = integers.format(value)

    fun percent(value: Double): String = resources.getString(R.string.analysis_percent, percentNumber(value))

    /** [value] percent without its sign, such as `71.4`. */
    fun percentNumber(value: Double): String = percents.format(value)

    /** [kilograms] in the app's weight unit, such as `12,450 kg`. */
    fun volume(kilograms: Double): String =
        resources.getString(
            R.string.analysis_volume_value,
            integers.format(UnitConverter.toDisplayWeight(kilograms, system)),
            weightUnit(),
        )

    /** The figure of [metric] of [figures]. */
    fun figure(
        metric: BreakdownMetric,
        figures: BreakdownFigures,
    ): String =
        when (metric) {
            BreakdownMetric.WORKOUTS -> count(figures.workouts)
            BreakdownMetric.SETS -> count(figures.sets)
            BreakdownMetric.REPS -> count(figures.reps)
            BreakdownMetric.VOLUME -> volume(figures.volumeKg)
        }

    /** A figure for a table cell: a dash for nothing. */
    fun cell(
        metric: BreakdownMetric,
        figures: BreakdownFigures,
    ): String =
        if (figures.value(metric) == 0.0) resources.getString(R.string.analysis_none) else figure(metric, figures)

    /** The unit of the chart's y axis for [metric]. */
    fun axisUnit(metric: BreakdownMetric): String =
        if (metric == BreakdownMetric.VOLUME) weightUnit() else metricLabel(metric)

    /** The value of [metric] of [figures] as the yearly chart and its axis use it: the volume in the app's weight unit. */
    fun chartValue(
        metric: BreakdownMetric,
        figures: BreakdownFigures,
    ): Double =
        if (metric == BreakdownMetric.VOLUME) {
            UnitConverter.toDisplayWeight(figures.volumeKg, system)
        } else {
            figures.value(metric)
        }

    /** A y axis value of the yearly chart, a whole number. */
    fun axisValue(value: Double): String = integers.format(value)

    private fun weightUnit(): String =
        resources.getString(if (system == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds)
}

@Composable
internal fun rememberAnalysisFormatter(system: UnitSystem): AnalysisFormatter {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(resources, locale, system) { AnalysisFormatter(resources, locale, system) }
}
