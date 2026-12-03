package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.core.domain.calc.GraphSeries
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.chart.ChartPoint
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChartSpec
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
