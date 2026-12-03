package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The colours of a bar chart: one colour per series (cycling when there are more series than colours) on the same
 * neutral axes as the line chart (docs/style-guide.md).
 */
data class BarChartColors(
    val series: List<Color>,
    val axis: Color,
    val grid: Color,
    val label: Color,
) {
    /** The colour of the series at [index]. */
    fun seriesColor(index: Int): Color = series[index % series.size]

    companion object {
        /** The colours of the current theme, so the chart reads in light and in dark. */
        @Composable
        fun current() =
            MaterialTheme.colorScheme.let {
                BarChartColors(
                    series = listOf(it.primary, it.tertiary, it.secondary, it.outline),
                    axis = it.outline,
                    grid = it.outlineVariant,
                    label = it.onSurfaceVariant,
                )
            }
    }
}
