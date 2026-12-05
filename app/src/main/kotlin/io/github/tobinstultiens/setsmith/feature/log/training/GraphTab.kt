package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRepCounts
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphSeries
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChart
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.GRAPH_METRIC_TAG
import io.github.tobinstultiens.setsmith.shared.GraphControlsRow
import io.github.tobinstultiens.setsmith.shared.GraphDropdownField
import io.github.tobinstultiens.setsmith.shared.GraphPage
import io.github.tobinstultiens.setsmith.shared.GraphPointLine
import io.github.tobinstultiens.setsmith.shared.GraphRangeRow
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate

/** Test tags of the chart and of the rep count field. */
internal const val GRAPH_CHART_TAG = "graph_chart"
internal const val GRAPH_REPS_TAG = "graph_reps"

/** The callbacks of the Graph tab. */
data class GraphActions(
    val onMetricChange: (GraphMetric) -> Unit = {},
    val onRangeChange: (GraphRange) -> Unit = {},
    val onStartChange: (LocalDate) -> Unit = {},
    val onEndChange: (LocalDate) -> Unit = {},
    val onRepCountChange: (Int) -> Unit = {},
    val onOptionsChange: (GraphOptions) -> Unit = {},
    val onPointSelect: (Int?) -> Unit = {},
    val onPointStep: (by: Int) -> Unit = {},
    val onGoToDayClick: (LocalDate) -> Unit = {},
    val onShareClick: () -> Unit = {},
)

/**
 * The Graph tab of the training screen (PRG-03, laid out by UI-06): the metric as one dropdown beside the options
 * menu (points, trend line, y axis at zero, share), the range as one row of segments, the chart with all the height
 * that is left, and under it the selected point with previous and next arrows and "Open day". The rep count of
 * "Weight for a rep count" is a second dropdown under the first. Stateless: [state] comes from [GraphViewModel].
 */
@Composable
fun GraphTab(
    state: GraphUiState,
    actions: GraphActions,
    modifier: Modifier = Modifier,
) {
    if (state.isLoading) return
    val formatter = rememberGraphFormatter()
    if (state.metrics.isEmpty()) {
        GraphMessage(stringResource(R.string.graph_empty_no_metrics), modifier.fillMaxSize())
        return
    }
    val series = state.series?.takeIf { it.points.isNotEmpty() && state.hasSets && !state.isRangeInverted }
    GraphPage(
        modifier = modifier,
        controls = { GraphControls(state, formatter, actions, canShare = series != null) },
        chart = {
            if (series != null) {
                GraphChart(state, series, formatter, actions)
            } else {
                GraphMessage(emptyText(state), Modifier.fillMaxSize())
            }
        },
        footer = { if (series != null) GraphFooter(state, series, formatter, actions) },
    )
}

@Composable
private fun emptyText(state: GraphUiState): String =
    stringResource(
        when {
            !state.hasSets -> R.string.graph_empty_no_sets
            state.isRangeInverted -> R.string.graph_empty_inverted
            else -> R.string.graph_empty_no_points
        },
    )

@Composable
private fun GraphControls(
    state: GraphUiState,
    formatter: GraphFormatter,
    actions: GraphActions,
    canShare: Boolean,
) {
    GraphControlsRow(
        options = state.options,
        onOptionsChange = actions.onOptionsChange,
        modifier = Modifier.padding(top = Spacing.Md, bottom = Spacing.Sm),
        onShare = actions.onShareClick,
        shareEnabled = canShare,
    ) { fieldModifier ->
        val name = state.metric?.let { formatter.metricLabel(it) }.orEmpty()
        GraphDropdownField(
            label = stringResource(R.string.graph_field_label),
            description = stringResource(R.string.graph_field_description, name),
            items = state.metrics,
            selected = state.metric,
            itemText = { formatter.metricLabel(it) },
            onSelect = actions.onMetricChange,
            tag = GRAPH_METRIC_TAG,
            modifier = fieldModifier,
        )
    }
    if (state.metric == GraphMetric.WEIGHT_FOR_REPS) {
        GraphControlsRepCount(state.repCount, actions.onRepCountChange)
    }
    GraphRangeRow(
        range = state.range,
        start = state.customStart,
        end = state.customEnd,
        formatDate = formatter::date,
        onRangeChange = actions.onRangeChange,
        onStartChange = actions.onStartChange,
        onEndChange = actions.onEndChange,
    )
}

@Composable
private fun GraphControlsRepCount(
    repCount: Int,
    onChange: (Int) -> Unit,
) {
    val text = pluralStringResource(R.plurals.graph_reps_count, repCount, repCount)
    GraphDropdownField(
        label = stringResource(R.string.graph_section_rep_count),
        description = stringResource(R.string.graph_rep_count_description, text),
        items = (GraphRepCounts.MIN..GraphRepCounts.MAX).toList(),
        selected = repCount,
        itemText = { pluralStringResource(R.plurals.graph_reps_count, it, it) },
        onSelect = onChange,
        tag = GRAPH_REPS_TAG,
        modifier = Modifier.padding(start = Spacing.Lg, end = Spacing.Lg, bottom = Spacing.Sm),
    )
}

@Composable
private fun GraphChart(
    state: GraphUiState,
    series: GraphSeries,
    formatter: GraphFormatter,
    actions: GraphActions,
) {
    LineChart(
        spec = formatter.chartSpec(series, state.repCount, state.options),
        selectedIndex = state.selectedIndex,
        onSelect = actions.onPointSelect,
        contentDescription =
            stringResource(
                R.string.graph_chart_description,
                formatter.axisTitle(series.metric, state.repCount, series.unit),
            ),
        pointDescription = { formatter.pointDescription(series, it) },
        modifier =
            Modifier
                .fillMaxSize()
                .padding(start = Spacing.Lg, end = Spacing.Lg, top = Spacing.Sm)
                .testTag(GRAPH_CHART_TAG),
    )
}

/** The selected point with previous and next (off at the ends; for Rep Maxes they step across rep counts). */
@Composable
private fun GraphFooter(
    state: GraphUiState,
    series: GraphSeries,
    formatter: GraphFormatter,
    actions: GraphActions,
) {
    val selected = state.selected
    val locale = LocalConfiguration.current.locales[0]
    val labels = unitLabels()
    val setFormatter = remember(state.weightSystem, locale, labels) { SetFormatter(state.weightSystem, locale, labels) }
    val line =
        selected?.let {
            formatter.pointLine(series, it, checkNotNull(state.selectedIndex), state.repCount) { set ->
                setFormatter.format(set, state.exerciseType)
            }
        }
    GraphPointLine(
        point = line,
        onStep = actions.onPointStep,
        onOpenDay = { selected?.let { actions.onGoToDayClick(it.date) } },
        modifier = Modifier.padding(top = Spacing.Xs),
    )
}

@Composable
private fun GraphMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().padding(Spacing.Lg), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
