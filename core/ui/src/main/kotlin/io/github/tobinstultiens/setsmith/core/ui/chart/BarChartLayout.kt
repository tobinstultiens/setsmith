package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density

/** One row of bars of a [BarChartSpec], one bar per group: [name] says what it is (a year) and [values] are its heights. */
class BarSeries(
    val name: String,
    val values: List<Double>,
)

/**
 * What a [BarChart] draws: grouped bars (PRG-06, the months of the yearly comparison). Every group in [groupLabels]
 * holds one bar of each of [series], side by side, so every series has one value per group. The y axis starts at zero
 * and is named by [yLabel]; [formatY] turns a tick into its text.
 */
class BarChartSpec(
    val groupLabels: List<String>,
    val series: List<BarSeries>,
    val formatY: (Double) -> String,
    val yLabel: String,
)

/**
 * Where the bars of a chart are on the screen: pure geometry, so that the drawing and the tests agree. [plot] is the
 * rectangle the bars stand in and [yTicks] are the labelled y values; every group has the same width.
 */
class BarChartLayout private constructor(
    val plot: Rect,
    val yMax: Double,
    val yTicks: List<Double>,
    private val groups: Int,
    private val seriesCount: Int,
) {
    val groupWidth: Float get() = if (groups == 0) 0f else plot.width / groups

    fun yPx(y: Double): Float = plot.bottom - (y / yMax).toFloat() * plot.height

    /** The x of the middle of group [group], where its label is centred. */
    fun groupCenter(group: Int): Float = plot.left + groupWidth * (group + HALF)

    /** The rectangle of the bar of [series] in [group] with the value [value]; a zero value has no height. */
    fun bar(
        group: Int,
        series: Int,
        value: Double,
    ): Rect {
        val inner = groupWidth * BARS_FRACTION
        val width = inner / seriesCount
        val left = plot.left + groupWidth * group + (groupWidth - inner) / 2 + width * series
        return Rect(left, yPx(value.coerceAtLeast(0.0)), left + width, plot.bottom)
    }

    companion object {
        private const val BARS_FRACTION = 0.8f
        private const val HALF = 0.5f
        private const val TARGET_TICKS = 4
        private const val TOP_MARGIN_FRACTION = 0.08

        /** The layout of [spec] on a chart of [width] by [height] pixels at [density], with the chart's own margins. */
        fun forScreen(
            spec: BarChartSpec,
            width: Float,
            height: Float,
            density: Density,
        ): BarChartLayout = of(spec, width, height, ChartDimensions.margins(density))

        fun of(
            spec: BarChartSpec,
            width: Float,
            height: Float,
            margins: ChartMargins,
        ): BarChartLayout {
            val plot = Rect(margins.left, margins.top, width - margins.right, height - margins.bottom)
            val highest = spec.series.maxOfOrNull { series -> series.values.maxOrNull() ?: 0.0 } ?: 0.0
            val yMax = if (highest > 0.0) highest * (1 + TOP_MARGIN_FRACTION) else 1.0
            val ticks = LineChartLayout.niceTicks(0.0, yMax, TARGET_TICKS)
            return BarChartLayout(plot, yMax, ticks, spec.groupLabels.size, maxOf(spec.series.size, 1))
        }
    }
}
