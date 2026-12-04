package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRepCounts
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChart
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.ChoiceRow
import io.github.tobinstultiens.setsmith.shared.GraphCustomRange
import io.github.tobinstultiens.setsmith.shared.GraphOptionsSection
import io.github.tobinstultiens.setsmith.shared.label
import java.time.LocalDate

/** Test tag of the chart. */
internal const val GRAPH_CHART_TAG = "graph_chart"

/** The callbacks of the Graph tab. */
data class GraphActions(
    val onMetricChange: (GraphMetric) -> Unit = {},
    val onRangeChange: (GraphRange) -> Unit = {},
    val onStartChange: (LocalDate) -> Unit = {},
    val onEndChange: (LocalDate) -> Unit = {},
    val onRepCountChange: (Int) -> Unit = {},
    val onOptionsChange: (GraphOptions) -> Unit = {},
    val onPointSelect: (Int?) -> Unit = {},
    val onShareClick: () -> Unit = {},
)

/**
 * The Graph tab of the training screen (PRG-03): the metric, the range, the rep count of "Weight for a rep count", the
 * chart with the value and date of the tapped point, the options and the share button. Stateless: [state] comes from
 * [GraphViewModel].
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
        GraphMessage(stringResource(R.string.graph_empty_no_metrics), modifier)
        return
    }
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader(stringResource(R.string.graph_section_metric))
        ChoiceRow(
            items = state.metrics,
            selected = state.metric,
            label = { formatter.metricLabel(it) },
            onSelect = actions.onMetricChange,
        )
        if (state.metric == GraphMetric.WEIGHT_FOR_REPS) {
            SectionHeader(stringResource(R.string.graph_section_rep_count))
            ChoiceRow(
                items = (GraphRepCounts.MIN..GraphRepCounts.MAX).toList(),
                selected = state.repCount,
                label = { it.toString() },
                onSelect = actions.onRepCountChange,
            )
        }
        SectionHeader(stringResource(R.string.graph_section_range))
        ChoiceRow(
            items = GraphRange.entries,
            selected = state.range,
            label = { stringResource(it.label()) },
            onSelect = actions.onRangeChange,
        )
        if (state.range == GraphRange.CUSTOM) {
            GraphCustomRange(
                state.customStart,
                state.customEnd,
                formatter::date,
                actions.onStartChange,
                actions.onEndChange,
            )
        }
        GraphBody(state, formatter, actions)
        GraphOptionsSection(state.options, actions.onOptionsChange)
        TextButton(
            onClick = actions.onShareClick,
            enabled = state.series?.points?.isNotEmpty() == true,
            modifier = Modifier.padding(horizontal = Spacing.Sm).heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(stringResource(R.string.graph_share))
        }
    }
}

@Composable
private fun GraphBody(
    state: GraphUiState,
    formatter: GraphFormatter,
    actions: GraphActions,
) {
    val series = state.series
    when {
        !state.hasSets -> {
            GraphMessage(stringResource(R.string.graph_empty_no_sets), Modifier.height(CHART_HEIGHT))
        }

        state.isRangeInverted -> {
            GraphMessage(stringResource(R.string.graph_empty_inverted), Modifier.height(CHART_HEIGHT))
        }

        series == null || series.points.isEmpty() -> {
            GraphMessage(stringResource(R.string.graph_empty_no_points), Modifier.height(CHART_HEIGHT))
        }

        else -> {
            val selected = state.selected
            Text(
                text =
                    if (selected == null) {
                        stringResource(R.string.graph_hint_tap)
                    } else {
                        formatter.selected(series, selected)
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.MinTouchTarget)
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                        .testTag(GRAPH_SELECTION_TAG),
            )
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
                        .fillMaxWidth()
                        .height(CHART_HEIGHT)
                        .padding(horizontal = Spacing.Lg)
                        .testTag(GRAPH_CHART_TAG),
            )
        }
    }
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

/** Test tag of the line that shows the tapped point. */
internal const val GRAPH_SELECTION_TAG = "graph_selection"

private val CHART_HEIGHT = 240.dp
