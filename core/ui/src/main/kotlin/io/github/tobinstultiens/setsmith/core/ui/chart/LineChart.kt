package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The colours of a chart: one accent line on neutral axes (docs/style-guide.md). */
data class LineChartColors(
    val line: Color,
    val axis: Color,
    val grid: Color,
    val label: Color,
    val background: Color,
) {
    companion object {
        /** The colours of the current theme, so the chart reads in light and in dark. */
        @Composable
        fun current() =
            MaterialTheme.colorScheme.let {
                LineChartColors(it.primary, it.outline, it.outlineVariant, it.onSurfaceVariant, it.background)
            }

        /** The light theme's colours on white, for an image that leaves the app (shared pictures are always light). */
        val Light =
            LineChartColors(
                line = Color(0xFF00695C),
                axis = Color(0xFF6F7979),
                grid = Color(0xFFD0D7D7),
                label = Color(0xFF475252),
                background = Color.White,
            )
    }
}

/** The sizes of what a chart draws, in dp; the margins leave room for the axis labels. */
internal object ChartDimensions {
    val MarginLeft = 56.dp
    val MarginTop = 22.dp
    val MarginRight = Spacing.Md
    val MarginBottom = 24.dp
    val LineWidth = 1.5.dp
    val GridWidth = 0.5.dp
    val PointRadius = 3.dp
    val SelectedRadius = 6.dp
    val TapRadius = 24.dp
    val Dash = 5.dp

    fun margins(density: Density) =
        with(density) { ChartMargins(MarginLeft.toPx(), MarginTop.toPx(), MarginRight.toPx(), MarginBottom.toPx()) }
}

/**
 * A line chart over x and y values (PRG-03, later the body tracker and the analysis screen): the y axis with its
 * name, the x axis with its labels, a line through [LineChartSpec.points], optional point markers and trend line.
 * Tapping near a point selects it ([onSelect] with its index), tapping elsewhere deselects it (null); which point is
 * selected is the caller's state, so it can survive rotation. The point is also offered to TalkBack as a custom
 * action named by [pointDescription]. The chart is drawn on a canvas; [LineChartLayout] holds the geometry.
 */
@Composable
fun LineChart(
    spec: LineChartSpec,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    contentDescription: String,
    pointDescription: (Int) -> String,
    modifier: Modifier = Modifier,
    colors: LineChartColors = LineChartColors.current(),
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.label)
    var size by remember { mutableStateOf(IntSize.Zero) }
    val layout =
        remember(spec, size, density) {
            LineChartLayout.of(spec, size.width.toFloat(), size.height.toFloat(), ChartDimensions.margins(density))
        }
    val actions =
        spec.points.indices.map { index ->
            CustomAccessibilityAction(pointDescription(index)) {
                onSelect(index)
                true
            }
        }
    Canvas(
        modifier =
            modifier
                .onSizeChanged { size = it }
                .semantics {
                    this.contentDescription = contentDescription
                    customActions = actions
                }.pointerInput(spec, layout) {
                    detectTapGestures { at ->
                        onSelect(layout.nearest(spec.points, at, ChartDimensions.TapRadius.toPx()))
                    }
                },
    ) {
        drawLineChart(spec, layout, colors, measurer, labelStyle, selectedIndex)
    }
}

/** Draws [spec] into this scope the way [layout] places it; shared by the screen and the shared image. */
internal fun DrawScope.drawLineChart(
    spec: LineChartSpec,
    layout: LineChartLayout,
    colors: LineChartColors,
    measurer: TextMeasurer,
    labelStyle: TextStyle,
    selectedIndex: Int?,
) {
    if (layout.plot.width <= 0f || layout.plot.height <= 0f) return
    drawAxes(spec, layout, colors, measurer, labelStyle)
    val positions = spec.points.map { layout.position(it) }
    val stroke = Stroke(width = ChartDimensions.LineWidth.toPx())
    spec.trend?.let { (from, to) ->
        val dash = ChartDimensions.Dash.toPx()
        drawLine(
            color = colors.label,
            start = layout.position(from),
            end = layout.position(to),
            strokeWidth = ChartDimensions.GridWidth.toPx() * 2,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
        )
    }
    positions.zipWithNext().forEach { (a, b) -> drawLine(colors.line, a, b, stroke.width) }
    if (spec.showPoints || positions.size == 1) {
        positions.forEach { drawCircle(colors.line, ChartDimensions.PointRadius.toPx(), it) }
    }
    selectedIndex?.let { positions.getOrNull(it) }?.let { at ->
        drawCircle(colors.background, ChartDimensions.SelectedRadius.toPx(), at)
        drawCircle(colors.line, ChartDimensions.SelectedRadius.toPx(), at, style = stroke)
        drawCircle(colors.line, ChartDimensions.PointRadius.toPx(), at)
    }
}

private fun DrawScope.drawAxes(
    spec: LineChartSpec,
    layout: LineChartLayout,
    colors: LineChartColors,
    measurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    val plot = layout.plot
    val gap = Spacing.Xs.toPx()
    drawText(measurer, spec.yLabel, Offset(0f, 0f), labelStyle, maxLines = 1)
    layout.yTicks.forEach { tick ->
        val y = layout.yPx(tick)
        drawLine(colors.grid, Offset(plot.left, y), Offset(plot.right, y), ChartDimensions.GridWidth.toPx())
        val text = measurer.measure(spec.formatY(tick), labelStyle, maxLines = 1)
        drawText(text, topLeft = Offset(plot.left - gap - text.size.width, y - text.size.height / 2f))
    }
    drawLine(
        colors.axis,
        Offset(plot.left, plot.bottom),
        Offset(plot.right, plot.bottom),
        ChartDimensions.LineWidth.toPx(),
    )
    spec.xTicks.filter { it >= layout.xMin && it <= layout.xMax }.forEach { tick ->
        val text = measurer.measure(spec.formatX(tick), labelStyle, maxLines = 1)
        val x = (layout.xPx(tick) - text.size.width / 2f).coerceIn(0f, maxOf(0f, size.width - text.size.width))
        drawText(text, topLeft = Offset(x, plot.bottom + gap))
    }
}
