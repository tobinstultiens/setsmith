package io.github.tobinstultiens.setsmith.feature.body

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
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
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.GraphControlsRow
import io.github.tobinstultiens.setsmith.shared.GraphDropdownField
import io.github.tobinstultiens.setsmith.shared.GraphPage
import io.github.tobinstultiens.setsmith.shared.GraphPointLine
import io.github.tobinstultiens.setsmith.shared.GraphPointLineState
import io.github.tobinstultiens.setsmith.shared.GraphRangeRow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToLong

/** Test tags of the graph screen's chart and its goal line. */
internal const val BODY_GRAPH_CHART_TAG = "body_graph_chart"
internal const val BODY_GRAPH_GOAL_TAG = "body_graph_goal"
internal const val BODY_GRAPH_MEASUREMENT_TAG = "body_graph_measurement"

private const val DATE_TICKS = 4

/** The callbacks of the Graph tab. */
data class MeasurementGraphActions(
    val onMeasurementChange: (Long) -> Unit = {},
    val onSetGoal: (kind: MeasurementGoalKind, value: Double) -> Unit = { _, _ -> },
    val onRangeChange: (GraphRange) -> Unit = {},
    val onStartChange: (LocalDate) -> Unit = {},
    val onEndChange: (LocalDate) -> Unit = {},
    val onOptionsChange: (GraphOptions) -> Unit = {},
    val onPointSelect: (Int?) -> Unit = {},
    val onPointStep: (by: Int) -> Unit = {},
    val onShowDate: (LocalDate) -> Unit = {},
)

/**
 * The Graph tab of the body tracker (BDY-02, laid out by UI-06 like the exercise graph): the measurement as a dropdown
 * beside the options menu, the range row, the goal (tapped to change it) with its remaining difference, the chart
 * with the goal line of a specific value and all the height that is left, and under it the selected point with
 * previous, next and the action that lists all measurements recorded on its date.
 */
@Composable
fun MeasurementGraphScreen(
    state: MeasurementGraphUiState,
    actions: MeasurementGraphActions,
    modifier: Modifier = Modifier,
) {
    val unit = state.unit
    if (!state.isLoading && unit == null) {
        EmptyMessage(stringResource(R.string.body_none_enabled), modifier)
    } else if (unit != null) {
        val dates = rememberBodyDates()
        GraphPage(
            modifier = modifier,
            controls = { BodyGraphControls(state, unit, dates, actions) },
            chart = { BodyChart(state, unit, dates, actions.onPointSelect) },
            footer = {
                if (state.hasEntries && state.points.isNotEmpty()) BodyPointLine(state, unit, dates, actions)
            },
        )
    }
}

/** The controls above the chart: the measurement and the options, the range, and the goal. */
@Composable
private fun BodyGraphControls(
    state: MeasurementGraphUiState,
    unit: ShownUnit,
    dates: BodyDates,
    actions: MeasurementGraphActions,
) {
    GraphControlsRow(
        options = state.options,
        onOptionsChange = actions.onOptionsChange,
        modifier = Modifier.padding(top = Spacing.Md, bottom = Spacing.Sm),
    ) { fieldModifier ->
        GraphDropdownField(
            label = stringResource(R.string.body_graph_field_label),
            description = stringResource(R.string.body_graph_field_description, state.name),
            items = state.measurements,
            selected = state.measurements.firstOrNull { it.id == state.measurementId },
            itemText = { it.name },
            onSelect = { actions.onMeasurementChange(it.id) },
            tag = BODY_GRAPH_MEASUREMENT_TAG,
            modifier = fieldModifier,
        )
    }
    GraphRangeRow(
        range = state.range,
        start = state.customStart,
        end = state.customEnd,
        formatDate = dates::medium,
        onRangeChange = actions.onRangeChange,
        onStartChange = actions.onStartChange,
        onEndChange = actions.onEndChange,
    )
    GoalLine(state, unit, actions.onSetGoal)
}

/**
 * "Goal: 75 kg, 2.3 kg to go down", "Goal: Decrease" with the arrow, or "Goal: No goal"; tapping it opens the goal
 * dialog.
 */
@Composable
private fun GoalLine(
    state: MeasurementGraphUiState,
    unit: ShownUnit,
    onSetGoal: (MeasurementGoalKind, Double) -> Unit,
) {
    var editGoal by rememberSaveable { mutableStateOf(false) }
    val goal = goalText(state.goal, unit)
    val remaining = state.status.remaining?.let { remainingText(it, unit, inline = true) }
    val text = remaining?.let { stringResource(R.string.body_goal_with_remaining, goal, it) } ?: goal
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { editGoal = true }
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
    if (editGoal) {
        MeasurementGoalDialog(
            measurementName = state.name,
            current = state.goal,
            suggestedValue = state.latestValue,
            unit = unit,
            onSave = { kind, value ->
                editGoal = false
                onSetGoal(kind, value)
            },
            onDismiss = { editGoal = false },
        )
    }
}

/** The selected point under the chart: previous and next, its value and date, and the action that lists its date. */
@Composable
private fun BodyPointLine(
    state: MeasurementGraphUiState,
    unit: ShownUnit,
    dates: BodyDates,
    actions: MeasurementGraphActions,
) {
    val point = state.selected
    val line =
        point?.let {
            val value = valueWithUnit(it.value, unit)
            val date = dates.medium(it.date)
            GraphPointLineState(
                value = stringResource(R.string.graph_point_value, value, state.name),
                date = date,
                index = checkNotNull(state.selectedIndex),
                count = state.points.size,
                previousDescription = stringResource(R.string.graph_previous_point),
                nextDescription = stringResource(R.string.graph_next_point),
                openDescription = stringResource(R.string.body_graph_open_day_description, value, date),
            )
        }
    GraphPointLine(
        point = line,
        onStep = actions.onPointStep,
        onOpenDay = { point?.let { actions.onShowDate(it.date) } },
        modifier = Modifier.padding(top = Spacing.Xs),
    )
}

@Composable
private fun BodyChart(
    state: MeasurementGraphUiState,
    unit: ShownUnit,
    dates: BodyDates,
    onPointSelect: (Int?) -> Unit,
) {
    val empty =
        when {
            !state.hasEntries -> R.string.body_graph_empty_no_entries
            state.isRangeInverted -> R.string.graph_empty_inverted
            state.points.isEmpty() -> R.string.body_graph_empty_no_points
            else -> null
        }
    if (empty != null) {
        GraphMessage(stringResource(empty))
        return
    }
    val pointText = pointTexts(state.points, unit, dates)
    val goalLabel = state.goalLine?.let { stringResource(R.string.body_goal_line_label, valueWithUnit(it, unit)) }
    val locale = currentLocale()
    LineChart(
        spec =
            bodyChartSpec(
                state,
                yLabel = unitLabel(unit),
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
                .fillMaxSize()
                .padding(start = Spacing.Lg, end = Spacing.Lg, top = Spacing.Sm)
                .testTag(BODY_GRAPH_CHART_TAG),
    )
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
        modifier = Modifier.fillMaxSize().padding(Spacing.Lg),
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
                    measurements = listOf(GraphMeasurementOption(1, "Body Weight"), GraphMeasurementOption(2, "Waist")),
                    measurementId = 1,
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
