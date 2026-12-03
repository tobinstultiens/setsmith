package io.github.tobinstultiens.setsmith.feature.log.training

import android.content.res.Resources
import android.text.format.DateFormat
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphPoint
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRepCounts
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphSeries
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphUnit
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.chart.ChartPoint
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChartSpec
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Turns the numbers and dates of a graph into the text the Graph tab and the shared picture show: values with the
 * display rounding of the rest of the app (at most 2 decimals), times as `h:mm:ss` and paces as `m:ss`, dates in the
 * locale's medium format. Everything user-visible comes from string resources.
 */
internal class GraphFormatter(
    private val resources: Resources,
    private val locale: Locale,
) {
    private val numberFormat =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = UnitConverter.DISPLAY_DECIMALS
            isGroupingUsed = false
        }
    private val mediumDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    private val shortDate = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale)

    fun date(date: LocalDate): String = mediumDate.format(date)

    fun dates(
        from: LocalDate,
        to: LocalDate,
    ): String = resources.getString(R.string.graph_dates_range, date(from), date(to))

    /** The name of [metric] as a choice: Weight for reps without a rep count, which is chosen next to it. */
    fun metricLabel(metric: GraphMetric): String =
        if (metric == GraphMetric.WEIGHT_FOR_REPS) {
            resources.getString(R.string.graph_metric_weight_for_reps)
        } else {
            metricName(metric, GraphRepCounts.FALLBACK)
        }

    fun metricName(
        metric: GraphMetric,
        repCount: Int,
    ): String =
        when (metric) {
            GraphMetric.ESTIMATED_ONE_REP_MAX -> {
                resources.getString(R.string.graph_metric_estimated_1rm)
            }

            GraphMetric.MAX_WEIGHT -> {
                resources.getString(R.string.graph_metric_max_weight)
            }

            GraphMetric.WORKOUT_VOLUME -> {
                resources.getString(R.string.graph_metric_workout_volume)
            }

            GraphMetric.WORKOUT_REPS -> {
                resources.getString(R.string.graph_metric_workout_reps)
            }

            GraphMetric.MAX_REPS -> {
                resources.getString(R.string.graph_metric_max_reps)
            }

            GraphMetric.WEIGHT_FOR_REPS -> {
                resources.getQuantityString(R.plurals.graph_weight_for_reps, repCount, repCount)
            }

            GraphMetric.REP_MAXES -> {
                resources.getString(R.string.graph_metric_rep_maxes)
            }

            GraphMetric.MAX_DISTANCE -> {
                resources.getString(R.string.graph_metric_max_distance)
            }

            GraphMetric.MAX_TIME -> {
                resources.getString(R.string.graph_metric_max_time)
            }

            GraphMetric.MAX_SPEED -> {
                resources.getString(R.string.graph_metric_max_speed)
            }

            GraphMetric.MAX_PACE -> {
                resources.getString(R.string.graph_metric_max_pace)
            }

            GraphMetric.TOTAL_DISTANCE -> {
                resources.getString(R.string.graph_metric_total_distance)
            }

            GraphMetric.TOTAL_TIME -> {
                resources.getString(R.string.graph_metric_total_time)
            }
        }

    /** The name of [unit] as written after a value; the durations name their format. */
    fun unitLabel(unit: GraphUnit): String =
        resources.getString(
            when (unit) {
                GraphUnit.KILOGRAMS -> R.string.unit_kilograms
                GraphUnit.POUNDS -> R.string.unit_pounds
                GraphUnit.REPS -> R.string.unit_reps
                GraphUnit.METRES -> R.string.unit_metres
                GraphUnit.KILOMETRES -> R.string.unit_kilometres
                GraphUnit.MILES -> R.string.unit_miles
                GraphUnit.FEET -> R.string.unit_feet
                GraphUnit.SECONDS -> R.string.graph_unit_hours_minutes_seconds
                GraphUnit.KILOMETRES_PER_HOUR -> R.string.graph_unit_kmh
                GraphUnit.MILES_PER_HOUR -> R.string.graph_unit_mph
                GraphUnit.PACE_PER_KILOMETRE -> R.string.graph_unit_min_per_km
                GraphUnit.PACE_PER_MILE -> R.string.graph_unit_min_per_mile
            },
        )

    /** A value on an axis, without its unit. */
    fun axisValue(
        unit: GraphUnit,
        value: Double,
    ): String = if (unit.isDuration) duration(value.roundToLong()) else numberFormat.format(value)

    /** A value with its unit, such as `98.19 kg`, `5:00 min/km` or `45:30`. */
    fun value(
        unit: GraphUnit,
        value: Double,
    ): String =
        when (unit) {
            GraphUnit.SECONDS -> duration(value.roundToLong())

            GraphUnit.PACE_PER_KILOMETRE, GraphUnit.PACE_PER_MILE -> "${duration(
                value.roundToLong(),
            )} ${unitLabel(unit)}"

            else -> "${numberFormat.format(value)} ${unitLabel(unit)}"
        }

    /** The name of the y axis: the metric and its unit, and for a pace that faster is higher. */
    fun axisTitle(
        metric: GraphMetric,
        repCount: Int,
        unit: GraphUnit,
    ): String =
        resources.getString(
            if (metric ==
                GraphMetric.MAX_PACE
            ) {
                R.string.graph_title_with_unit_inverted
            } else {
                R.string.graph_title_with_unit
            },
            metricName(metric, repCount),
            unitLabel(unit),
        )

    /** What a tapped point says: its value and its date (for Rep Maxes also the rep count). */
    fun selected(
        series: GraphSeries,
        point: GraphPoint,
    ): String =
        if (series.byReps) {
            val reps = point.x.toInt()
            resources.getString(
                R.string.graph_selected_reps,
                value(series.unit, point.value),
                resources.getQuantityString(R.plurals.graph_reps_count, reps, reps),
                date(point.date),
            )
        } else {
            resources.getString(R.string.graph_selected, value(series.unit, point.value), date(point.date))
        }

    /** The description of one point for TalkBack: the same as what tapping it shows. */
    fun pointDescription(
        series: GraphSeries,
        index: Int,
    ): String = selected(series, series.points[index])

    /** The chart of [series] with the [options]: the one mapping used by the screen and by the shared picture. */
    fun chartSpec(
        series: GraphSeries,
        repCount: Int,
        options: GraphOptions,
    ): LineChartSpec {
        val points = series.points.map { ChartPoint(it.x, it.value) }
        val trend =
            series.trend?.takeIf { options.showTrendLine && points.size >= 2 }?.let { line ->
                ChartPoint(points.first().x, line.valueAt(points.first().x)) to
                    ChartPoint(points.last().x, line.valueAt(points.last().x))
            }
        return LineChartSpec(
            points = points,
            xTicks = xTicks(series),
            formatX = { x ->
                if (series.byReps) x.toInt().toString() else shortDate.format(LocalDate.ofEpochDay(x.toLong()))
            },
            formatY = { y -> axisValue(series.unit, y) },
            yLabel = axisTitle(series.metric, repCount, series.unit),
            trend = trend,
            invertY = series.lowerIsBetter,
            showPoints = options.showPoints,
            startAtZero = options.startAtZero,
        )
    }

    private fun xTicks(series: GraphSeries): List<Double> {
        val xs = series.points.map { it.x }
        if (xs.isEmpty()) return emptyList()
        if (series.byReps) return xs
        val first = xs.first()
        val last = xs.last()
        val steps = DATE_TICKS - 1
        return (0..steps).map { first + ((last - first) * it / steps).roundToLong() }.distinct()
    }

    private fun duration(totalSeconds: Long): String {
        val (hours, minutes, seconds) = Durations.split(totalSeconds)
        return if (hours > 0) {
            "%d:%02d:%02d".format(locale, hours, minutes, seconds)
        } else {
            "%d:%02d".format(locale, minutes, seconds)
        }
    }

    private companion object {
        const val DATE_TICKS = 4
    }
}
