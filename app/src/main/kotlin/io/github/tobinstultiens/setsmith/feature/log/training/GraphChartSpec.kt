package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphPoint
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphPointSource
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphSeries
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.chart.ChartPoint
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChartSpec
import io.github.tobinstultiens.setsmith.shared.GraphPointLineState
import java.time.LocalDate
import kotlin.math.roundToLong

private const val DATE_TICKS = 4

/** The description of one point of [series] for TalkBack: the same as what tapping it shows. */
internal fun GraphFormatter.pointDescription(
    series: GraphSeries,
    index: Int,
): String = selected(series, series.points[index])

/** The chart of [series] with the [options]: the one mapping used by the screen and by the shared picture. */
internal fun GraphFormatter.chartSpec(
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

// Four evenly spaced days from the first to the last point (fewer when they coincide); Rep Maxes label every rep count.
private fun xTicks(series: GraphSeries): List<Double> {
    val xs = series.points.map { it.x }
    val steps = DATE_TICKS - 1
    return when {
        series.byReps || xs.isEmpty() -> xs
        else -> (0..steps).map { xs.first() + ((xs.last() - xs.first()) * it / steps).roundToLong() }.distinct()
    }
}

/**
 * The line under the chart for [point], the one at [index] of [series]: its value with what it came from, its date,
 * and the texts TalkBack reads. What it came from is the set behind the point in the app's usual set text ([setText]),
 * or the day's number of sets for a total ("4 sets"); Rep Maxes name the rep count, and a point without a source
 * (never one of an exercise series) the metric.
 */
internal fun GraphFormatter.pointLine(
    series: GraphSeries,
    point: GraphPoint,
    index: Int,
    repCount: Int,
    setText: (WorkoutSet) -> String,
): GraphPointLineState {
    val shown = value(series.unit, point.value)
    val source = point.source
    val inBrackets =
        when {
            series.byReps -> {
                val reps = point.x.toInt()
                resources.getQuantityString(R.plurals.graph_reps_count, reps, reps)
            }

            source is GraphPointSource.SingleSet -> {
                setText(source.set)
            }

            source is GraphPointSource.DaySets -> {
                resources.getQuantityString(R.plurals.graph_day_sets, source.count, source.count)
            }

            else -> {
                metricName(series.metric, repCount)
            }
        }
    val spoken =
        if (source is GraphPointSource.SingleSet && !series.byReps) {
            resources.getString(R.string.graph_source_set, inBrackets)
        } else {
            inBrackets
        }
    val date = date(point.date)
    return GraphPointLineState(
        value = resources.getString(R.string.graph_point_value, shown, inBrackets),
        date = date,
        index = index,
        count = series.points.size,
        previousDescription =
            resources.getString(if (series.byReps) R.string.graph_previous_reps else R.string.graph_previous_point),
        nextDescription =
            resources.getString(if (series.byReps) R.string.graph_next_reps else R.string.graph_next_point),
        openDescription = resources.getString(R.string.graph_open_day_description, shown, spoken, date),
    )
}
