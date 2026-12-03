package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.AnalysisPeriods
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownFigures
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownShares
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate

/** The test tag of the row of the category or exercise with the given id. */
internal fun breakdownRowTag(id: Long) = "analysis_row_$id"

/** The test tag of the row of the month or week that starts on the given day. */
internal fun childRowTag(day: LocalDate) = "analysis_child_$day"

internal const val TOTAL_ROW_TAG = "analysis_total"

/** The breakdown view (PRG-06): the period and its navigation, the figures per category or exercise, the drill-down. */
internal fun LazyListScope.breakdownItems(
    state: BreakdownUiState,
    formatter: AnalysisFormatter,
    actions: AnalysisActions,
) {
    item {
        ChoiceRow(
            items = AnalysisPeriods.kinds,
            selected = state.period,
            label = formatter::periodLabel,
            onSelect = actions.onPeriodChange,
        )
    }
    item {
        if (state.period == StatisticsPeriodKind.CUSTOM) {
            CustomRange(state.start, state.end, formatter, actions.onStartChange, actions.onEndChange)
        } else {
            PeriodNavigator(formatter.periodTitle(state.period, state.span), state.hasNext, actions.onStep)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
    val total = state.total
    val category = state.openCategory
    if (category != null) item { OpenCategoryHeader(category) }
    if (total == null) {
        item {
            val inverted = state.span.isInverted
            val message = if (inverted) R.string.analysis_empty_inverted else R.string.analysis_empty_period
            AnalysisMessage(stringResource(message))
        }
        return
    }
    item { MetricHeader(state.metric, formatter, actions.onMetricChange) }
    item { TotalRow(total, state.metric, formatter) }
    items(state.rows, key = { it.id }) { row ->
        BreakdownRowItem(
            row = row,
            metric = state.metric,
            formatter = formatter,
            onClick = if (category == null) ({ actions.onCategoryOpen(row.id) }) else null,
        )
    }
    if (category == null) {
        item {
            Text(
                text = stringResource(R.string.analysis_workouts_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            )
        }
    }
    childItems(state, formatter, actions)
}

private fun LazyListScope.childItems(
    state: BreakdownUiState,
    formatter: AnalysisFormatter,
    actions: AnalysisActions,
) {
    if (state.children.isEmpty()) return
    item {
        val title =
            if (state.period ==
                StatisticsPeriodKind.YEAR
            ) {
                R.string.analysis_months_title
            } else {
                R.string.analysis_weeks_title
            }
        ControlTitle(stringResource(title))
    }
    items(state.children, key = { it.anchor.toString() }) { child ->
        ChildRow(child, state.metric, formatter) { actions.onChildOpen(child) }
    }
}

/** The four figure names as the column heads; choosing one orders and measures the rows by it. */
@Composable
private fun MetricHeader(
    selected: BreakdownMetric,
    formatter: AnalysisFormatter,
    onSelect: (BreakdownMetric) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg)) {
        BreakdownMetric.entries.forEach { metric ->
            val isSelected = metric == selected
            Text(
                text = formatter.metricLabel(metric),
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = Spacing.MinTouchTarget)
                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(metric) })
                        .padding(vertical = Spacing.Md),
            )
        }
    }
}

@Composable
private fun TotalRow(
    total: BreakdownFigures,
    selected: BreakdownMetric,
    formatter: AnalysisFormatter,
) {
    val description =
        stringResource(
            R.string.analysis_total_description,
            formatter.count(total.workouts),
            formatter.count(total.sets),
            formatter.count(total.reps),
            formatter.volume(total.volumeKg),
        )
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(TOTAL_ROW_TAG)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    ) {
        Column(modifier = Modifier.clearAndSetSemantics {}) {
            Text(stringResource(R.string.analysis_total), style = MaterialTheme.typography.titleSmall)
            FigureCells(total, null, selected, formatter)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun BreakdownRowItem(
    row: BreakdownRowUi,
    metric: BreakdownMetric,
    formatter: AnalysisFormatter,
    onClick: (() -> Unit)?,
) {
    val shares = row.shares
    val figures = row.figures
    val description =
        stringResource(
            R.string.analysis_row_description,
            row.name,
            formatter.count(figures.workouts),
            formatter.percentNumber(shares.workouts),
            formatter.count(figures.sets),
            formatter.percentNumber(shares.sets),
            formatter.count(figures.reps),
            formatter.percentNumber(shares.reps),
            formatter.volume(figures.volumeKg),
            formatter.percentNumber(shares.volume),
        )
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(breakdownRowTag(row.id))
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    ) {
        Column(modifier = Modifier.clearAndSetSemantics {}) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryMarker(Color(row.color))
                Spacer(Modifier.width(Spacing.Sm))
                Text(text = row.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            }
            ShareBar(fraction = (shares.of(metric) / PERCENT).toFloat(), color = Color(row.color))
            FigureCells(figures, shares, metric, formatter)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** A bar as wide as [fraction] (0 to 1) of the track, in the colour of the category. */
@Composable
private fun ShareBar(
    fraction: Float,
    color: Color,
) {
    Box(
        modifier =
            Modifier
                .padding(vertical = Spacing.Xs)
                .fillMaxWidth()
                .height(BAR_HEIGHT)
                .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(BAR_HEIGHT).background(color))
    }
}

/** The four figures side by side, each with its percentage when [shares] is given; the chosen one is accented. */
@Composable
private fun FigureCells(
    figures: BreakdownFigures,
    shares: BreakdownShares?,
    selected: BreakdownMetric,
    formatter: AnalysisFormatter,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        BreakdownMetric.entries.forEach { metric ->
            val isSelected = metric == selected
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(
                    text = formatter.figure(metric, figures),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                if (shares != null) {
                    Text(
                        text = formatter.percent(shares.of(metric)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChildRow(
    child: ChildPeriodUi,
    metric: BreakdownMetric,
    formatter: AnalysisFormatter,
    onClick: () -> Unit,
) {
    val title = formatter.childTitle(child.kind, child.span)
    val figures = child.figures
    val summary =
        if (figures.isEmpty) {
            stringResource(R.string.analysis_none)
        } else {
            BreakdownMetric.entries.joinToString(" · ") {
                "${formatter.figure(it, figures)} ${formatter.metricLabel(it).lowercase()}"
            }
        }
    val description = stringResource(R.string.analysis_child_description, title, summary)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .testTag(childRowTag(child.anchor))
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    ) {
        Column(modifier = Modifier.weight(1f).clearAndSetSemantics {}) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = if (figures.isEmpty) "" else formatter.figure(metric, figures),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

private const val PERCENT = 100.0
private val BAR_HEIGHT = Spacing.Xs + Spacing.Xs / 2
