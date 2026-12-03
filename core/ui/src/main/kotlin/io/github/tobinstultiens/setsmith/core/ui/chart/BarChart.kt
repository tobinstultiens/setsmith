package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import kotlin.math.ceil

/**
 * A chart of grouped bars (PRG-06): the y axis from zero with its name, one label per group under the axis (every
 * second or third one when they do not fit) and, in each group, one bar for each series. It is read-only: the numbers
 * are shown beside it by the caller, so the chart offers [contentDescription] as its text for TalkBack. Drawn on a
 * canvas; [BarChartLayout] holds the geometry.
 */
@Composable
fun BarChart(
    spec: BarChartSpec,
    contentDescription: String,
    modifier: Modifier = Modifier,
    colors: BarChartColors = BarChartColors.current(),
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.label)
    var size by remember { mutableStateOf(IntSize.Zero) }
    val layout =
        remember(spec, size, density) {
            BarChartLayout.forScreen(spec, size.width.toFloat(), size.height.toFloat(), density)
        }
    Canvas(
        modifier =
            modifier
                .onSizeChanged { size = it }
                .semantics { this.contentDescription = contentDescription },
    ) {
        drawBarChart(spec, layout, colors, measurer, labelStyle)
    }
}

private fun DrawScope.drawBarChart(
    spec: BarChartSpec,
    layout: BarChartLayout,
    colors: BarChartColors,
    measurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    val plot = layout.plot
    if (plot.width <= 0f || plot.height <= 0f) return
    val gap = Spacing.Xs.toPx()
    drawText(measurer, spec.yLabel, Offset(0f, 0f), labelStyle, maxLines = 1)
    layout.yTicks.forEach { tick ->
        val y = layout.yPx(tick)
        drawLine(colors.grid, Offset(plot.left, y), Offset(plot.right, y), ChartDimensions.GridWidth.toPx())
        val text = measurer.measure(spec.formatY(tick), labelStyle, maxLines = 1)
        drawText(text, topLeft = Offset(plot.left - gap - text.size.width, y - text.size.height / 2f))
    }
    spec.series.forEachIndexed { seriesIndex, series ->
        series.values.forEachIndexed { group, value ->
            val bar = layout.bar(group, seriesIndex, value)
            if (bar.height > 0f) drawRect(colors.seriesColor(seriesIndex), bar.topLeft, Size(bar.width, bar.height))
        }
    }
    drawLine(
        colors.axis,
        Offset(plot.left, plot.bottom),
        Offset(plot.right, plot.bottom),
        ChartDimensions.LineWidth.toPx(),
    )
    val labels = spec.groupLabels.map { measurer.measure(it, labelStyle, maxLines = 1) }
    val widest = labels.maxOfOrNull { it.size.width } ?: 0
    val stride = if (layout.groupWidth <= 0f) 1 else ceil(widest / layout.groupWidth).toInt().coerceAtLeast(1)
    labels.forEachIndexed { group, text ->
        if (group % stride == 0) {
            drawText(text, topLeft = Offset(layout.groupCenter(group) - text.size.width / 2f, plot.bottom + gap))
        }
    }
}
