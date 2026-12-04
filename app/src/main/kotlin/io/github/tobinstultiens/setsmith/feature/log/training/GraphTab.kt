package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRepCounts
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphSeries
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChart
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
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
    val onPointStep: (by: Int) -> Unit = {},
    val onGoToDayClick: (LocalDate) -> Unit = {},
    val onShareClick: () -> Unit = {},
)

/**
 * The Graph tab of the training screen (PRG-03): the metric, the range, the rep count of "Weight for a rep count", the
 * chart with the value and date of the tapped point, the options and the share button. Under the chart a selected point
 * has previous and next controls (off at the ends; for Rep Maxes they step across rep counts) and "Go to day" for the
 * point's date. Stateless: [state] comes from [GraphViewModel].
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
            GraphPoints(state, series, formatter, actions)
        }
    }
}

@Composable
private fun GraphPoints(
    state: GraphUiState,
    series: GraphSeries,
    formatter: GraphFormatter,
    actions: GraphActions,
) {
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
    if (selected != null) {
        PointControls(
            index = checkNotNull(state.selectedIndex),
            count = series.points.size,
            byReps = series.byReps,
            dateText = formatter.date(selected.date),
            onStep = actions.onPointStep,
            onGoToDayClick = { actions.onGoToDayClick(selected.date) },
        )
    }
}

/**
 * Previous and next point and "Go to day" for the selected point at [index] of [count]; the controls are off at the ends.
 * [byReps] names them after rep counts (Rep Maxes). [dateText] names the day for TalkBack.
 */
@Composable
private fun PointControls(
    index: Int,
    count: Int,
    byReps: Boolean,
    dateText: String,
    onStep: (by: Int) -> Unit,
    onGoToDayClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onStep(-1) }, enabled = index > 0, modifier = Modifier.testTag(GRAPH_PREVIOUS_TAG)) {
            Icon(
                SetsmithIcons.ChevronLeft,
                contentDescription =
                    stringResource(if (byReps) R.string.graph_previous_reps else R.string.graph_previous_point),
            )
        }
        IconButton(
            onClick = { onStep(1) },
            enabled = index < count - 1,
            modifier = Modifier.testTag(GRAPH_NEXT_TAG),
        ) {
            Icon(
                SetsmithIcons.ChevronRight,
                contentDescription =
                    stringResource(if (byReps) R.string.graph_next_reps else R.string.graph_next_point),
            )
        }
        Spacer(Modifier.weight(1f))
        val description = stringResource(R.string.graph_go_to_day_description, dateText)
        TextButton(
            onClick = onGoToDayClick,
            modifier = Modifier.heightIn(min = Spacing.MinTouchTarget).semantics { contentDescription = description },
        ) {
            Text(stringResource(R.string.graph_go_to_day))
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

/** Test tags of the controls of the selected point. */
internal const val GRAPH_PREVIOUS_TAG = "graph_previous"
internal const val GRAPH_NEXT_TAG = "graph_next"

/** Test tag of the line that shows the tapped point. */
internal const val GRAPH_SELECTION_TAG = "graph_selection"

private val CHART_HEIGHT = 240.dp
