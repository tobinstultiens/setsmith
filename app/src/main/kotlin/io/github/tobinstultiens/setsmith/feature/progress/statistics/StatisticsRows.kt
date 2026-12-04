package io.github.tobinstultiens.setsmith.feature.progress.statistics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseStatistics
import io.github.tobinstultiens.setsmith.core.domain.calc.PaceUnit
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticBest
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate

/** One line of the statistics: [label] and its [value]; a [kind] marks a max or best, [best] is its set if any. */
internal data class StatisticRow(
    val label: String,
    val value: String,
    val kind: StatisticKind? = null,
    val best: StatisticBest? = null,
)

/** The rows of the statistics: the totals, then the max and best values, only those the exercise type has. */
internal data class StatisticRows(
    val totals: List<StatisticRow>,
    val bests: List<StatisticRow>,
)

/** The max and best values of an exercise of [type], in the order the screen lists them. */
private fun bestKinds(type: ExerciseType): List<StatisticKind> =
    listOfNotNull(
        StatisticKind.MAX_WEIGHT.takeIf { type.hasWeight },
        StatisticKind.MAX_REPS.takeIf { type.hasReps },
        StatisticKind.MAX_SET_VOLUME.takeIf { type.hasWeight && type.hasReps },
        StatisticKind.BEST_ONE_REP_MAX.takeIf { type.hasWeight && type.hasReps },
        StatisticKind.MAX_DISTANCE.takeIf { type.hasDistance },
        StatisticKind.MAX_TIME.takeIf { type.hasTime },
        StatisticKind.MAX_SPEED.takeIf { type == ExerciseType.DISTANCE_AND_TIME },
        StatisticKind.BEST_PACE.takeIf { type == ExerciseType.DISTANCE_AND_TIME },
    )

private fun StatisticKind.label(): Int =
    when (this) {
        StatisticKind.MAX_WEIGHT -> R.string.statistics_max_weight
        StatisticKind.MAX_REPS -> R.string.statistics_max_reps
        StatisticKind.MAX_SET_VOLUME -> R.string.statistics_max_set_volume
        StatisticKind.BEST_ONE_REP_MAX -> R.string.statistics_best_one_rep_max
        StatisticKind.MAX_DISTANCE -> R.string.statistics_max_distance
        StatisticKind.MAX_TIME -> R.string.statistics_max_time
        StatisticKind.MAX_SPEED -> R.string.statistics_max_speed
        StatisticKind.BEST_PACE -> R.string.statistics_best_pace
    }

@Composable
internal fun rememberStatisticsFormatter(weightSystem: UnitSystem): StatisticsFormatter {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    return remember(weightSystem, locale, labels) { StatisticsFormatter(weightSystem, locale, labels) }
}

@Composable
internal fun statisticRows(
    type: ExerciseType,
    stats: ExerciseStatistics,
    weightSystem: UnitSystem,
): StatisticRows {
    val formatter = rememberStatisticsFormatter(weightSystem)
    val none = stringResource(R.string.statistics_no_value)
    val bests =
        bestKinds(type).map { kind ->
            val best = stats.best(kind)
            val text = best?.let { bestText(kind, it.value, stats, formatter) }
            StatisticRow(stringResource(kind.label()), text ?: none, kind, best)
        }
    return StatisticRows(totalRows(stats, formatter), bests)
}

@Composable
private fun totalRows(
    stats: ExerciseStatistics,
    formatter: StatisticsFormatter,
): List<StatisticRow> {
    val distanceUnit = stats.distanceUnit ?: DistanceUnit.METRES
    return listOfNotNull(
        StatisticRow(stringResource(R.string.statistics_workouts), stats.workouts.toString()),
        StatisticRow(stringResource(R.string.statistics_sets), stats.sets.toString()),
        stats.reps?.let { StatisticRow(stringResource(R.string.statistics_reps), it.toString()) },
        stats.volumeKg?.let { StatisticRow(stringResource(R.string.statistics_volume), formatter.weight(it)) },
        stats.weightKg?.let { StatisticRow(stringResource(R.string.statistics_total_weight), formatter.weight(it)) },
        stats.distanceMetres?.let {
            StatisticRow(stringResource(R.string.statistics_total_distance), formatter.distance(it, distanceUnit))
        },
        stats.durationSeconds?.let {
            StatisticRow(stringResource(R.string.statistics_total_time), formatter.duration(it))
        },
    )
}

/** The text of the max or best value of [kind]: weights, distances (in the unit of the totals), times, speed, pace. */
@Composable
private fun bestText(
    kind: StatisticKind,
    value: Double,
    stats: ExerciseStatistics,
    formatter: StatisticsFormatter,
): String {
    val miles = stats.paceUnit == PaceUnit.MILE
    return when (kind) {
        StatisticKind.MAX_WEIGHT, StatisticKind.MAX_SET_VOLUME, StatisticKind.BEST_ONE_REP_MAX -> {
            formatter.weight(value)
        }

        StatisticKind.MAX_REPS -> {
            value.toInt().toString()
        }

        StatisticKind.MAX_DISTANCE -> {
            formatter.distance(value, stats.distanceUnit ?: DistanceUnit.METRES)
        }

        StatisticKind.MAX_TIME -> {
            formatter.duration(value.toLong())
        }

        StatisticKind.MAX_SPEED -> {
            val res = if (miles) R.string.statistics_speed_mph else R.string.statistics_speed_kmh
            stringResource(res, formatter.number(value))
        }

        StatisticKind.BEST_PACE -> {
            val res = if (miles) R.string.statistics_pace_mi else R.string.statistics_pace_km
            stringResource(res, formatter.pace(value.toInt()))
        }
    }
}

/** Adds the totals and the bests, with the set behind the open one directly under its row. */
internal fun LazyListScope.statisticSections(
    rows: StatisticRows,
    state: StatisticsUiState,
    onStatisticClick: (StatisticKind) -> Unit,
    onPanelDismiss: () -> Unit,
    onGoToDay: (LocalDate) -> Unit,
) {
    item(key = "totals-header") { SectionHeader(stringResource(R.string.statistics_section_totals)) }
    items(rows.totals, key = { "total-${it.label}" }) { row -> ValueRow(row, onClick = null) }
    if (rows.bests.isNotEmpty()) {
        item(key = "bests-header") { SectionHeader(stringResource(R.string.statistics_section_bests)) }
        items(rows.bests, key = { "best-${it.kind}" }) { row ->
            Column {
                ValueRow(
                    row,
                    onClick =
                        row.kind?.takeIf { row.best != null }?.let { kind ->
                            { onStatisticClick(kind) }
                        },
                )
                val panel = state.panel
                if (panel != null && panel.kind == row.kind) {
                    SetPanel(panel.best, state, onPanelDismiss, onGoToDay)
                }
            }
        }
    }
}

@Composable
private fun ValueRow(
    row: StatisticRow,
    onClick: (() -> Unit)?,
) {
    val clickLabel = stringResource(R.string.statistics_show_set)
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .let {
                        if (onClick !=
                            null
                        ) {
                            it.clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick)
                        } else {
                            it
                        }
                    }.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Text(text = row.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                text = row.value,
                style = MaterialTheme.typography.bodyLarge,
                color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * The set behind a max or best value: its date and its values in the row format used for sets elsewhere, with "Go to
 * day" (the home screen on that date) next to Close.
 */
@Composable
private fun SetPanel(
    best: StatisticBest,
    state: StatisticsUiState,
    onDismiss: () -> Unit,
    onGoToDay: (LocalDate) -> Unit,
) {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val setText = SetFormatter(state.weightSystem, locale, labels).format(best.set, state.exerciseType)
    Column {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            Text(
                text = stringResource(R.string.statistics_panel_date, dateFormat().format(best.set.date)),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.statistics_panel_set, setText),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    onClick = { onGoToDay(best.set.date) },
                    modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.statistics_go_to_day))
                }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                    Text(stringResource(R.string.statistics_close))
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
