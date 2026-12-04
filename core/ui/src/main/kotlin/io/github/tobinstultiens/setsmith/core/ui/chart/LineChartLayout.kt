package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/** One point of a line chart, in the units of its axes. The chart knows nothing about what they mean. */
data class ChartPoint(
    val x: Double,
    val y: Double,
)

/**
 * What a [LineChart] draws. [points] are ordered by x. [trend] is the two ends of a straight line drawn over them
 * (or null). [xTicks] are the x values that get a label; [formatX] and [formatY] turn an axis value into its text and
 * [yLabel] names the y axis (its unit). With [invertY] a lower value is drawn higher (a pace). With [startAtZero]
 * the y axis starts at zero, otherwise at the lowest value with a margin. A single point is drawn even when
 * [showPoints] is off, since a line needs two. [referenceY] is the y value of a dashed horizontal line across the plot
 * (the average of the workout durations, the goal of a body measurement); the y axis always reaches it. [referenceLabel]
 * is written at the right end of that line (above it, or below it where there is no room above); without one the line
 * has no text, as before.
 */
class LineChartSpec(
    val points: List<ChartPoint>,
    val xTicks: List<Double>,
    val formatX: (Double) -> String,
    val formatY: (Double) -> String,
    val yLabel: String,
    val trend: Pair<ChartPoint, ChartPoint>? = null,
    val invertY: Boolean = false,
    val showPoints: Boolean = true,
    val startAtZero: Boolean = false,
    val referenceY: Double? = null,
    val referenceLabel: String? = null,
)

/** Space around the plot area in pixels: room for the axis labels and the name of the y axis. */
data class ChartMargins(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * Where the values of a chart are on the screen: pure geometry shared by the drawing, the taps and the image of a
 * chart, so that all three agree. [plot] is the rectangle the data is drawn in; [yTicks] are the labelled y values.
 */
class LineChartLayout private constructor(
    val plot: Rect,
    val xMin: Double,
    val xMax: Double,
    val yMin: Double,
    val yMax: Double,
    val invertY: Boolean,
    val yTicks: List<Double>,
) {
    fun xPx(x: Double): Float = plot.left + ((x - xMin) / (xMax - xMin)).toFloat() * plot.width

    fun yPx(y: Double): Float {
        val fraction = ((y - yMin) / (yMax - yMin)).toFloat()
        return if (invertY) plot.top + fraction * plot.height else plot.bottom - fraction * plot.height
    }

    fun position(point: ChartPoint) = Offset(xPx(point.x), yPx(point.y))

    /** The index of the point nearest to [at] within [maxDistance] pixels, or null when there is none. */
    fun nearest(
        points: List<ChartPoint>,
        at: Offset,
        maxDistance: Float,
    ): Int? =
        points.indices
            .map { it to distance(position(points[it]), at) }
            .filter { it.second <= maxDistance }
            .minByOrNull { it.second }
            ?.first

    private fun distance(
        a: Offset,
        b: Offset,
    ): Float = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y))

    companion object {
        private const val EDGE_FRACTION = 0.04
        private const val Y_MARGIN_FRACTION = 0.08
        private const val FLAT_MARGIN_FRACTION = 0.1
        private const val TARGET_TICKS = 4
        private const val TICK_EPSILON = 1e-9
        private val NICE_STEPS = listOf(1.0, 2.0, 2.5, 5.0, 10.0)

        /** The layout of [spec] on a chart of [width] by [height] pixels at [density], with the chart's own margins. */
        fun forScreen(
            spec: LineChartSpec,
            width: Float,
            height: Float,
            density: Density,
        ): LineChartLayout = of(spec, width, height, ChartDimensions.margins(density))

        fun of(
            spec: LineChartSpec,
            width: Float,
            height: Float,
            margins: ChartMargins,
        ): LineChartLayout {
            val plot = Rect(margins.left, margins.top, width - margins.right, height - margins.bottom)
            val values =
                spec.points.map { it.y } + listOfNotNull(spec.trend?.first?.y, spec.trend?.second?.y, spec.referenceY)
            val xs = spec.points.map { it.x }
            val (xMin, xMax) = xRange(xs.minOrNull() ?: 0.0, xs.maxOrNull() ?: 1.0)
            val (yMin, yMax) = yRange(values.minOrNull() ?: 0.0, values.maxOrNull() ?: 1.0, spec.startAtZero)
            return LineChartLayout(plot, xMin, xMax, yMin, yMax, spec.invertY, niceTicks(yMin, yMax, TARGET_TICKS))
        }

        // A little air at both ends so the first and last point are not on the edge; a single x gets a range of 2.
        private fun xRange(
            min: Double,
            max: Double,
        ): Pair<Double, Double> {
            if (max <= min) return (min - 1) to (max + 1)
            val edge = (max - min) * EDGE_FRACTION
            return (min - edge) to (max + edge)
        }

        private fun yRange(
            min: Double,
            max: Double,
            startAtZero: Boolean,
        ): Pair<Double, Double> {
            val span = max - min
            val flat = if (span > 0.0) span else maxOf(abs(max) * FLAT_MARGIN_FRACTION, 1.0)
            val margin = if (span > 0.0) span * Y_MARGIN_FRACTION else flat
            val top = max + margin
            val bottom = if (startAtZero) minOf(0.0, min) else min - margin
            return if (startAtZero && bottom == top) bottom to bottom + 1.0 else bottom to top
        }

        /** About [target] round values (1, 2, 2.5, 5 times a power of ten) inside [min] to [max]. */
        fun niceTicks(
            min: Double,
            max: Double,
            target: Int,
        ): List<Double> {
            val rough = (max - min) / target
            if (rough <= 0.0 || !rough.isFinite()) return listOf(min)
            val magnitude = 10.0.pow(floor(log10(rough)))
            val step =
                NICE_STEPS.map { it * magnitude }.firstOrNull { it >= rough } ?: (NICE_STEPS.last() * magnitude)
            val first = ceil(min / step - TICK_EPSILON)
            val last = floor(max / step + TICK_EPSILON)
            return (first.toLong()..last.toLong()).map { it * step }
        }
    }
}
