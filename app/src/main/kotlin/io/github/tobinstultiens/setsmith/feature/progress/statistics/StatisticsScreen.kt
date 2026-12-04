package io.github.tobinstultiens.setsmith.feature.progress.statistics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseStatistics
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticBest
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private fun StatisticsPeriodKind.title(): Int =
    when (this) {
        StatisticsPeriodKind.WORKOUT -> R.string.statistics_period_workout
        StatisticsPeriodKind.WEEK -> R.string.statistics_period_week
        StatisticsPeriodKind.MONTH -> R.string.statistics_period_month
        StatisticsPeriodKind.YEAR -> R.string.statistics_period_year
        StatisticsPeriodKind.ALL_TIME -> R.string.statistics_period_all_time
        StatisticsPeriodKind.CUSTOM -> R.string.statistics_period_custom
    }

/**
 * The statistics tab of one exercise's progress screen (PRG-04): the period at the top (this workout, week, month, year, all time or a
 * custom range) with the dates it covers, then the totals and the "max" and "best" values the exercise type has.
 * Tapping a max or best value shows the set behind it, with its date, a "Go to day" that calls [onGoToDay] with that
 * date, and Close.
 */
@Composable
fun StatisticsTab(
    state: StatisticsUiState,
    onPeriodChange: (StatisticsPeriodKind) -> Unit,
    onStartChange: (LocalDate) -> Unit,
    onEndChange: (LocalDate) -> Unit,
    onStatisticClick: (StatisticKind) -> Unit,
    onPanelDismiss: () -> Unit,
    onGoToDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        PeriodSelector(state.periods, state.period, spanText(state.span), onPeriodChange)
        if (state.period == StatisticsPeriodKind.CUSTOM) {
            CustomRangeSection(state.start, state.end, onStartChange, onEndChange)
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (!state.isLoading) {
            val statistics = state.statistics
            if (statistics == null) {
                val message =
                    if (state.span.isInverted) R.string.statistics_empty_inverted else R.string.statistics_empty
                Empty(stringResource(message))
            } else {
                StatisticsList(state, statistics, onStatisticClick, onPanelDismiss, onGoToDay)
            }
        }
    }
}

/** The test tag of the period selector. */
internal const val PERIOD_SELECTOR_TAG = "statistics-period"

/**
 * The period as one dropdown: the chosen period with the dates it covers, and a menu of all of them. Six periods do
 * not fit one row at 360 dp without clipping their names, so they are a list, as the graph's metric is.
 */
@Composable
private fun PeriodSelector(
    periods: List<StatisticsPeriodKind>,
    selected: StatisticsPeriodKind,
    dates: String,
    onPeriodChange: (StatisticsPeriodKind) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val name = stringResource(selected.title())
    val description = stringResource(R.string.statistics_period_selector, name)
    Box {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(role = Role.DropdownList, onClick = { expanded = true })
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                    .testTag(PERIOD_SELECTOR_TAG)
                    .semantics(mergeDescendants = true) { contentDescription = "$description, $dates" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = dates,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(SetsmithIcons.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            periods.forEach { kind ->
                DropdownMenuItem(
                    text = { Text(stringResource(kind.title())) },
                    leadingIcon = {
                        if (kind == selected) Icon(SetsmithIcons.Check, contentDescription = null)
                    },
                    onClick = {
                        expanded = false
                        onPeriodChange(kind)
                    },
                )
            }
        }
    }
}

/** The dates a period covers, such as "31 Aug 2026 to 6 Sep 2026". */
@Composable
private fun spanText(span: DateSpan): String {
    val dates = dateFormat()
    val start = span.start
    val end = span.end
    return when {
        start != null && end != null && start == end -> {
            stringResource(R.string.statistics_dates_day, dates.format(start))
        }

        start != null && end != null -> {
            stringResource(R.string.statistics_dates_range, dates.format(start), dates.format(end))
        }

        start != null -> {
            stringResource(R.string.statistics_dates_from, dates.format(start))
        }

        end != null -> {
            stringResource(R.string.statistics_dates_until, dates.format(end))
        }

        else -> {
            stringResource(R.string.statistics_dates_all)
        }
    }
}

@Composable
private fun StatisticsList(
    state: StatisticsUiState,
    statistics: ExerciseStatistics,
    onStatisticClick: (StatisticKind) -> Unit,
    onPanelDismiss: () -> Unit,
    onGoToDay: (LocalDate) -> Unit,
) {
    val rows = statisticRows(state.exerciseType, statistics, state.weightSystem)
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        statisticSections(rows, state, onStatisticClick, onPanelDismiss, onGoToDay)
    }
}

@Composable
private fun Empty(text: String) {
    Box(modifier = Modifier.fillMaxSize().padding(Spacing.Lg), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun dateFormat(): DateTimeFormatter =
    DateTimeFormatter
        .ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(LocalConfiguration.current.locales[0])

@PreviewLightDark
@Composable
private fun StatisticsTabPreview() {
    val set = WorkoutSet(id = 1, exerciseId = 1, date = LocalDate.of(2026, 11, 2), weightKg = 90.0, reps = 4)
    SetsmithTheme {
        StatisticsTab(
            state =
                StatisticsUiState(
                    isLoading = false,
                    exerciseType = ExerciseType.WEIGHT_AND_REPS,
                    weightSystem = UnitSystem.METRIC,
                    period = StatisticsPeriodKind.MONTH,
                    span = DateSpan(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)),
                    statistics =
                        ExerciseStatistics(
                            workouts = 3,
                            sets = 9,
                            reps = 40,
                            volumeKg = 3200.0,
                            maxWeight = StatisticBest(90.0, set),
                        ),
                ),
            onPeriodChange = {},
            onStartChange = {},
            onEndChange = {},
            onStatisticClick = {},
            onPanelDismiss = {},
            onGoToDay = {},
        )
    }
}
