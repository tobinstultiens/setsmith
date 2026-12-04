package io.github.tobinstultiens.setsmith.feature.body

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRemaining
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphPoint
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.chart.ChartPoint
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChart
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChartSpec
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepperLogic
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.ChoiceRow
import io.github.tobinstultiens.setsmith.shared.GraphCustomRange
import io.github.tobinstultiens.setsmith.shared.GraphOptionsSection
import io.github.tobinstultiens.setsmith.shared.label
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToLong

/** Test tags of the graph screen's chart, its tapped point and its goal line. */
internal const val BODY_GRAPH_CHART_TAG = "body_graph_chart"
internal const val BODY_GRAPH_SELECTION_TAG = "body_graph_selection"
internal const val BODY_GRAPH_GOAL_TAG = "body_graph_goal"

private val CHART_HEIGHT = 240.dp
private const val DATE_TICKS = 4

/** The callbacks of the graph screen. */
data class MeasurementGraphActions(
    val onBack: () -> Unit = {},
    val onRangeChange: (GraphRange) -> Unit = {},
    val onStartChange: (LocalDate) -> Unit = {},
    val onEndChange: (LocalDate) -> Unit = {},
    val onOptionsChange: (GraphOptions) -> Unit = {},
    val onPointSelect: (Int?) -> Unit = {},
    val onShowDate: (LocalDate) -> Unit = {},
)

/**
 * The graph of one measurement (BDY-02): the range, the goal with its remaining difference, the chart with the value
 * and date of the tapped point (with an action to list all measurements recorded on that date) and the goal line of a specific value, and the options shared with the exercise graphs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementGraphScreen(
    state: MeasurementGraphUiState,
    actions: MeasurementGraphActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(actions.onBack) },
            )
        },
    ) { padding ->
        val unit = state.unit
        if (!state.isLoading && unit != null) {
            val dates = rememberBodyDates()
            Column(modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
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
                        dates::medium,
                        actions.onStartChange,
                        actions.onEndChange,
                    )
                }
                GoalLine(state, unit)
                GraphBody(state, unit, dates, actions.onPointSelect, actions.onShowDate)
                GraphOptionsSection(state.options, actions.onOptionsChange)
            }
        }
    }
}

/** "Goal: 75 kg, 2.3 kg to go down", "Goal: Decrease" with the arrow, or "Goal: No goal". */
@Composable
private fun GoalLine(
    state: MeasurementGraphUiState,
    unit: ShownUnit,
) {
    val goal = goalText(state.goal, unit)
    val remaining = state.status.remaining?.let { remainingText(it, unit, inline = true) }
    val text = remaining?.let { stringResource(R.string.body_goal_with_remaining, goal, it) } ?: goal
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                .semantics(mergeDescendants = true) {}
                .testTag(BODY_GRAPH_GOAL_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Text(
            text = stringResource(R.string.body_goal),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(text = text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
        state.status.arrow?.let { GoalArrowIcon(it) }
    }
}

/** The value and date of the tapped point (or the hint to tap one) and, for a tapped point, the action to list its date. */
@Composable
private fun SelectedPoint(
    state: MeasurementGraphUiState,
    text: String?,
    onShowDate: (LocalDate) -> Unit,
) {
    // One row, so tapping a point does not move the chart under the finger.
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Text(
            text = text ?: stringResource(R.string.graph_hint_tap),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).testTag(BODY_GRAPH_SELECTION_TAG),
        )
        state.selected?.let { point ->
            TextButton(onClick = { onShowDate(point.date) }) { Text(stringResource(R.string.body_graph_all_on_date)) }
        }
    }
}

@Composable
private fun GraphBody(
    state: MeasurementGraphUiState,
    unit: ShownUnit,
    dates: BodyDates,
    onPointSelect: (Int?) -> Unit,
    onShowDate: (LocalDate) -> Unit,
) {
    when {
        !state.hasEntries -> {
            GraphMessage(stringResource(R.string.body_graph_empty_no_entries))
        }

        state.isRangeInverted -> {
            GraphMessage(stringResource(R.string.graph_empty_inverted))
        }

        state.points.isEmpty() -> {
            GraphMessage(stringResource(R.string.body_graph_empty_no_points))
        }

        else -> {
            val pointText = pointTexts(state.points, unit, dates)
            SelectedPoint(state, pointText.getOrNull(state.selectedIndex ?: -1), onShowDate)
            val unitText = unitLabel(unit)
            val goalLabel =
                state.goalLine?.let {
                    stringResource(
                        R.string.body_goal_line_label,
                        valueWithUnit(it, unit),
                    )
                }
            val locale = currentLocale()
            LineChart(
                spec =
                    bodyChartSpec(
                        state,
                        yLabel = unitText,
                        goalLabel = goalLabel,
                        formatX = { dates.short(LocalDate.ofEpochDay(it.toLong())) },
                        formatY = { NumberStepperLogic.format(it, locale) },
                    ),
                selectedIndex = state.selectedIndex,
                onSelect = onPointSelect,
                contentDescription =
                    state.goalLine?.let {
                        stringResource(R.string.body_graph_description_with_goal, state.name, valueWithUnit(it, unit))
                    } ?: stringResource(R.string.graph_chart_description, state.name),
                pointDescription = { pointText[it] },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(CHART_HEIGHT)
                        .padding(horizontal = Spacing.Lg)
                        .testTag(BODY_GRAPH_CHART_TAG),
            )
        }
    }
}

/** What tapping each point shows, and TalkBack reads for it: "81.5 kg on 2 Dec 2026". */
@Composable
private fun pointTexts(
    points: List<GraphPoint>,
    unit: ShownUnit,
    dates: BodyDates,
): List<String> =
    points.map {
        stringResource(R.string.graph_selected, valueWithUnit(it.value, unit), dates.medium(it.date))
    }

/**
 * The chart of [state]: one point per day on a time axis, the trend line and the zero axis as the options say, and the
 * goal of a specific value as a labelled dashed line that the y axis always reaches.
 */
internal fun bodyChartSpec(
    state: MeasurementGraphUiState,
    yLabel: String,
    goalLabel: String?,
    formatX: (Double) -> String,
    formatY: (Double) -> String,
): LineChartSpec {
    val points = state.points.map { ChartPoint(it.x, it.value) }
    val trend =
        state.trend?.takeIf { state.options.showTrendLine }?.let { line ->
            ChartPoint(points.first().x, line.valueAt(points.first().x)) to
                ChartPoint(points.last().x, line.valueAt(points.last().x))
        }
    val first = points.first().x
    val last = points.last().x
    val steps = DATE_TICKS - 1
    return LineChartSpec(
        points = points,
        xTicks = (0..steps).map { first + ((last - first) * it / steps).roundToLong() }.distinct(),
        formatX = formatX,
        formatY = formatY,
        yLabel = yLabel,
        trend = trend,
        showPoints = state.options.showPoints,
        startAtZero = state.options.startAtZero,
        referenceY = state.goalLine,
        referenceLabel = goalLabel,
    )
}

@Composable
private fun GraphMessage(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth().height(CHART_HEIGHT).padding(Spacing.Lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The date formats of the graph: a short one ("2 Dec") for the axis, a medium one for a tapped point. */
internal class BodyDates(
    private val shortFormat: DateTimeFormatter,
    private val mediumFormat: DateTimeFormatter,
) {
    fun short(date: LocalDate): String = shortFormat.format(date)

    fun medium(date: LocalDate): String = mediumFormat.format(date)
}

@Composable
private fun rememberBodyDates(): BodyDates {
    val locale = currentLocale()
    return remember(locale) {
        BodyDates(
            DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale),
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale),
        )
    }
}

@PreviewLightDark
@Composable
private fun MeasurementGraphScreenPreview() {
    val start = LocalDate.of(2026, 10, 1)
    SetsmithTheme {
        MeasurementGraphScreen(
            state =
                MeasurementGraphUiState(
                    isLoading = false,
                    name = "Body Weight",
                    unit = ShownUnit(MeasurementUnit.KILOGRAMS),
                    hasEntries = true,
                    points =
                        listOf(82.4, 82.0, 81.7, 81.9, 81.2).mapIndexed { index, value ->
                            val date = start.plusDays(index * 7L)
                            GraphPoint(date.toEpochDay().toDouble(), value, date)
                        },
                    goal = GoalSummary(MeasurementGoalKind.SPECIFIC_VALUE, 79.0),
                    status = GoalStatus(remaining = GoalRemaining.ToGo(2.2, ValueDirection.DOWN)),
                    options = GraphOptions(showTrendLine = true),
                ),
            actions = MeasurementGraphActions(),
        )
    }
}
