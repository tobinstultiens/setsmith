package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.YearlyComparison
import io.github.tobinstultiens.setsmith.core.ui.chart.BarChart
import io.github.tobinstultiens.setsmith.core.ui.chart.BarChartColors
import io.github.tobinstultiens.setsmith.core.ui.chart.BarChartSpec
import io.github.tobinstultiens.setsmith.core.ui.chart.BarSeries
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

internal const val YEARLY_CHART_TAG = "analysis_yearly_chart"
internal const val YEARLY_TABLE_TAG = "analysis_yearly_table"

/** The yearly comparison (PRG-06): choose the figure, the years and what to limit it to; bars and a table below. */
internal fun LazyListScope.yearlyItems(
    state: YearlyUiState,
    formatter: AnalysisFormatter,
    actions: AnalysisActions,
) {
    item {
        ChoiceRow(
            items = BreakdownMetric.entries,
            selected = state.metric,
            label = formatter::metricLabel,
            onSelect = actions.onYearlyMetricChange,
        )
    }
    item {
        ControlTitle(stringResource(R.string.analysis_years_title))
        MultiChoiceRow(
            items = state.availableYears,
            selected = state.years,
            label = { it.toString() },
            onToggle = actions.onYearToggle,
        )
    }
    item { FilterRows(state, actions) }
    val comparison = state.comparison
    if (comparison == null || comparison.isEmpty) {
        item { AnalysisMessage(stringResource(R.string.analysis_yearly_empty)) }
        return
    }
    item { YearlyChart(comparison, state.metric, formatter) }
    item { YearlyTable(comparison, state.metric, formatter) }
}

@Composable
private fun FilterRows(
    state: YearlyUiState,
    actions: AnalysisActions,
) {
    val allCategories = stringResource(R.string.analysis_filter_all_categories)
    val allExercises = stringResource(R.string.analysis_filter_all_exercises)
    ControlTitle(stringResource(R.string.analysis_filter_title))
    ChoiceRow(
        items = listOf<Long?>(null) + state.categories.map { it.id },
        selected = state.categoryId,
        label = { id -> state.categories.firstOrNull { it.id == id }?.name ?: allCategories },
        onSelect = actions.onYearlyCategoryChange,
    )
    if (state.categoryId != null) {
        ChoiceRow(
            items = listOf<Long?>(null) + state.exercises.map { it.id },
            selected = state.exerciseId,
            label = { id -> state.exercises.firstOrNull { it.id == id }?.name ?: allExercises },
            onSelect = actions.onYearlyExerciseChange,
        )
    }
}

@Composable
private fun YearlyChart(
    comparison: YearlyComparison,
    metric: BreakdownMetric,
    formatter: AnalysisFormatter,
) {
    val spec =
        BarChartSpec(
            groupLabels = (1..MONTHS).map(formatter::monthName),
            series =
                comparison.years.map { year ->
                    BarSeries(year.year.toString(), year.months.map { formatter.chartValue(metric, it) })
                },
            formatY = formatter::axisValue,
            yLabel = formatter.axisUnit(metric),
        )
    val colors = BarChartColors.current()
    val description =
        stringResource(
            R.string.analysis_yearly_chart_description,
            formatter.metricLabel(metric),
            comparison.years.joinToString { it.year.toString() },
        )
    BarChart(
        spec = spec,
        contentDescription = description,
        colors = colors,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(CHART_HEIGHT)
                .padding(horizontal = Spacing.Lg)
                .testTag(YEARLY_CHART_TAG),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    ) {
        comparison.years.forEachIndexed { index, year ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(Spacing.Md).background(colors.seriesColor(index)))
                Spacer(Modifier.width(Spacing.Xs))
                Text(year.year.toString(), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** The numbers of the chart: a row per month, a column per year, and the figures of each year in the last row. */
@Composable
private fun YearlyTable(
    comparison: YearlyComparison,
    metric: BreakdownMetric,
    formatter: AnalysisFormatter,
) {
    Column(modifier = Modifier.fillMaxWidth().testTag(YEARLY_TABLE_TAG)) {
        TableRow(
            first = stringResource(R.string.analysis_yearly_table_month),
            cells = comparison.years.map { it.year.toString() },
            isHeader = true,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        for (month in 1..MONTHS) {
            TableRow(formatter.monthName(month), comparison.years.map { formatter.cell(metric, it.months[month - 1]) })
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        TableRow(
            first = stringResource(R.string.analysis_yearly_total),
            cells = comparison.years.map { formatter.cell(metric, it.total) },
            isHeader = true,
        )
    }
}

@Composable
private fun TableRow(
    first: String,
    cells: List<String>,
    isHeader: Boolean = false,
) {
    val weight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(horizontal = Spacing.Lg),
    ) {
        Text(first, style = MaterialTheme.typography.bodyMedium, fontWeight = weight, modifier = Modifier.weight(1f))
        cells.forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = weight,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private const val MONTHS = 12
private val CHART_HEIGHT = 240.dp
private val ROW_HEIGHT = 32.dp
