package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.DurationSeries
import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.ui.chart.ChartPoint
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChart
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChartSpec
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import kotlin.math.roundToLong

internal const val DURATION_CHART_TAG = "analysis_duration_chart"
internal const val DURATION_AVERAGE_TAG = "analysis_duration_average"
internal const val DURATION_SELECTION_TAG = "analysis_duration_selection"

/** The workout duration view (PRG-06): the range, the average as a number, and one point per workout with the average line. */
internal fun LazyListScope.durationItems(
    state: DurationUiState,
    formatter: AnalysisFormatter,
    actions: AnalysisActions,
) {
    item {
        ChoiceRow(
            items = GraphRange.entries,
            selected = state.range,
            label = formatter::rangeLabel,
            onSelect = actions.onRangeChange,
        )
    }
    item {
        if (state.range == GraphRange.CUSTOM) {
            CustomRange(state.start, state.end, formatter, actions.onDurationStartChange, actions.onDurationEndChange)
        }
    }
    val series = state.series
    if (series == null) {
        item {
            val inverted = state.span.isInverted
            val message =
                if (inverted) R.string.analysis_duration_empty_inverted else R.string.analysis_duration_empty
            AnalysisMessage(stringResource(message))
        }
        return
    }
    item { DurationSummary(state, series, formatter) }
    item { DurationChart(state, series, formatter, actions.onPointSelect) }
}

@Composable
private fun DurationSummary(
    state: DurationUiState,
    series: DurationSeries,
    formatter: AnalysisFormatter,
) {
    val selected = state.selectedIndex?.let { series.points[it] }
    Text(
        text =
            stringResource(
                R.string.analysis_duration_average,
                formatter.duration(series.averageSeconds),
                series.points.size,
            ),
        style = MaterialTheme.typography.titleMedium,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = Spacing.Lg,
                    vertical = Spacing.Sm,
                ).testTag(DURATION_AVERAGE_TAG),
    )
    Text(
        text =
            if (selected == null) {
                stringResource(R.string.analysis_duration_hint)
            } else {
                stringResource(
                    R.string.analysis_duration_selected,
                    formatter.date(selected.date),
                    formatter.duration(selected.seconds),
                )
            },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                .testTag(DURATION_SELECTION_TAG),
    )
}

@Composable
private fun DurationChart(
    state: DurationUiState,
    series: DurationSeries,
    formatter: AnalysisFormatter,
    onSelect: (Int?) -> Unit,
) {
    val spec = durationChartSpec(series, formatter, stringResource(R.string.analysis_duration_axis))
    val descriptions =
        series.points.map { point ->
            stringResource(
                R.string.analysis_duration_selected,
                formatter.date(point.date),
                formatter.duration(point.seconds),
            )
        }
    LineChart(
        spec = spec,
        selectedIndex = state.selectedIndex,
        onSelect = onSelect,
        contentDescription = stringResource(R.string.analysis_duration_chart_description),
        pointDescription = { index -> descriptions[index] },
        modifier =
            Modifier
                .fillMaxWidth()
                .height(CHART_HEIGHT)
                .padding(horizontal = Spacing.Lg)
                .testTag(DURATION_CHART_TAG),
    )
}

/** The graph of [series]: x is the day number, y the minutes, and the average is the dashed horizontal line. */
internal fun durationChartSpec(
    series: DurationSeries,
    formatter: AnalysisFormatter,
    axisTitle: String,
): LineChartSpec {
    val points =
        series.points.map {
            ChartPoint(
                it.date.toEpochDay().toDouble(),
                it.seconds / Durations.SECONDS_PER_MINUTE.toDouble(),
            )
        }
    val first = points.first().x
    val last = points.last().x
    val steps = DATE_TICKS - 1
    return LineChartSpec(
        points = points,
        xTicks = (0..steps).map { first + ((last - first) * it / steps).roundToLong() }.distinct(),
        formatX = { x -> formatter.shortDate(LocalDate.ofEpochDay(x.toLong())) },
        formatY = { y -> formatter.axisValue(y) },
        yLabel = axisTitle,
        startAtZero = true,
        referenceY = series.averageSeconds / Durations.SECONDS_PER_MINUTE.toDouble(),
    )
}

private const val DATE_TICKS = 4
private val CHART_HEIGHT = 240.dp
