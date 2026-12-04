package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** The least height of the chart (UI-06), at which the page scrolls instead of shrinking it further. */
internal val GraphMinChartHeight = 300.dp

/**
 * The page of a graph: the [controls], then the [chart], then the [footer]. The chart takes all the height the
 * controls and the footer leave, but never less than [GraphMinChartHeight]; when the three do not fit the screen, the
 * page scrolls. The chart's slot is measured to its exact size, so [chart] should fill it.
 */
@Composable
internal fun GraphPage(
    controls: @Composable () -> Unit,
    chart: @Composable () -> Unit,
    footer: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewport = constraints.maxHeight
        val minChart = with(LocalDensity.current) { GraphMinChartHeight.roundToPx() }
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Layout(
                modifier = Modifier.fillMaxWidth(),
                content = {
                    Column(Modifier.fillMaxWidth()) { controls() }
                    Box(Modifier.fillMaxSize()) { chart() }
                    Column(Modifier.fillMaxWidth()) { footer() }
                },
            ) { measurables, incoming ->
                val width = incoming.maxWidth
                val loose = Constraints(minWidth = width, maxWidth = width)
                val top = measurables[0].measure(loose)
                val bottom = measurables[2].measure(loose)
                val chartHeight = maxOf(minChart, viewport - top.height - bottom.height)
                val middle = measurables[1].measure(Constraints.fixed(width, chartHeight))
                layout(width, top.height + chartHeight + bottom.height) {
                    top.placeRelative(0, 0)
                    middle.placeRelative(0, top.height)
                    bottom.placeRelative(0, top.height + chartHeight)
                }
            }
        }
    }
}
