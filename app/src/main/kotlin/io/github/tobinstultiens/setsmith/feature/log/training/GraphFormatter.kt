package io.github.tobinstultiens.setsmith.feature.log.training

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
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
    internal val resources: Resources,
    private val locale: Locale,
) {
    private val numberFormat =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = UnitConverter.DISPLAY_DECIMALS
            isGroupingUsed = false
        }
    private val mediumDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    internal val shortDate = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale)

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
        if (unit == GraphUnit.REPS) {
            resources.getQuantityString(R.plurals.unit_reps, 2)
        } else {
            resources.getString(
                when (unit) {
                    GraphUnit.KILOGRAMS -> R.string.unit_kilograms
                    GraphUnit.POUNDS -> R.string.unit_pounds
                    GraphUnit.METRES -> R.string.unit_metres
                    GraphUnit.KILOMETRES -> R.string.unit_kilometres
                    GraphUnit.MILES -> R.string.unit_miles
                    GraphUnit.FEET -> R.string.unit_feet
                    GraphUnit.SECONDS -> R.string.graph_unit_hours_minutes_seconds
                    GraphUnit.KILOMETRES_PER_HOUR -> R.string.graph_unit_kmh
                    GraphUnit.MILES_PER_HOUR -> R.string.graph_unit_mph
                    GraphUnit.PACE_PER_KILOMETRE -> R.string.graph_unit_min_per_km
                    GraphUnit.PACE_PER_MILE -> R.string.graph_unit_min_per_mile
                    GraphUnit.REPS -> error("handled above")
                },
            )
        }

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

    private fun duration(totalSeconds: Long): String {
        val (hours, minutes, seconds) = Durations.split(totalSeconds)
        return if (hours > 0) {
            "%d:%02d:%02d".format(locale, hours, minutes, seconds)
        } else {
            "%d:%02d".format(locale, minutes, seconds)
        }
    }
}

@Composable
internal fun rememberGraphFormatter(): GraphFormatter {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(resources, locale) { GraphFormatter(resources, locale) }
}
