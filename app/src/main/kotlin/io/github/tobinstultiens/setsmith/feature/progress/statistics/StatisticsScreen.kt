package io.github.tobinstultiens.setsmith.feature.progress.statistics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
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
 * The statistics of one exercise (PRG-04): the period at the top (this workout, week, month, year, all time or a
 * custom range) with the dates it covers, then the totals and the "max" and "best" values the exercise type has.
 * Tapping a max or best value shows the set behind it, with its date, a "Go to day" that calls [onGoToDay] with that
 * date, and Close.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    state: StatisticsUiState,
    onBackClick: () -> Unit,
    onPeriodChange: (StatisticsPeriodKind) -> Unit,
    onStartChange: (LocalDate) -> Unit,
    onEndChange: (LocalDate) -> Unit,
    onStatisticClick: (StatisticKind) -> Unit,
    onPanelDismiss: () -> Unit,
    onGoToDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.statistics_title, state.exerciseName)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            PeriodTabs(state.periods, state.period, onPeriodChange)
            if (state.period == StatisticsPeriodKind.CUSTOM) {
                CustomRangeSection(state.start, state.end, onStartChange, onEndChange)
            } else {
                Text(
                    text = spanText(state.span),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
                )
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
}

@Composable
private fun PeriodTabs(
    periods: List<StatisticsPeriodKind>,
    selected: StatisticsPeriodKind,
    onPeriodChange: (StatisticsPeriodKind) -> Unit,
) {
    PrimaryScrollableTabRow(selectedTabIndex = periods.indexOf(selected).coerceAtLeast(0), edgePadding = 0.dp) {
        periods.forEach { kind ->
            Tab(
                selected = kind == selected,
                onClick = { onPeriodChange(kind) },
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                text = { Text(stringResource(kind.title())) },
            )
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
private fun StatisticsScreenPreview() {
    val set = WorkoutSet(id = 1, exerciseId = 1, date = LocalDate.of(2026, 11, 2), weightKg = 90.0, reps = 4)
    SetsmithTheme {
        StatisticsScreen(
            state =
                StatisticsUiState(
                    isLoading = false,
                    exerciseName = "Bench press",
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
            onBackClick = {},
            onPeriodChange = {},
            onStartChange = {},
            onEndChange = {},
            onStatisticClick = {},
            onPanelDismiss = {},
            onGoToDay = {},
        )
    }
}
