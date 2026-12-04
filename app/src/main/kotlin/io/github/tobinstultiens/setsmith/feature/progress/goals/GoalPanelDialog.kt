package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalSource
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalState
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate

internal const val GOAL_PANEL_TAG = "goal-panel"

/**
 * What is behind a goal's current value: for a set-based goal type the set (its date and values), for a workout-based
 * one the day with that exercise's sets and their total. "Go to day" opens that day on the home screen. Without a
 * current value it says there are no sets in the goal's dates.
 */
@Composable
internal fun GoalPanelDialog(
    row: GoalRow,
    onGoToDay: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val source = row.current?.source
    val day =
        when (source) {
            is GoalSource.OneSet -> source.set.date
            is GoalSource.OneDay -> source.date
            null -> null
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(GOAL_PANEL_TAG),
        title = { Text(stringResource(R.string.goal_panel_title, row.exerciseName, stringResource(row.type.label()))) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            ) {
                Text(currentToTarget(row), style = MaterialTheme.typography.titleMedium)
                if (source == null) {
                    Text(stringResource(R.string.goal_panel_none), style = MaterialTheme.typography.bodyMedium)
                } else {
                    SourceLines(row, source)
                }
                Text(
                    text = stringResource(R.string.goal_panel_dates, windowText(row.start, row.end)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            if (day != null) {
                TextButton(onClick = { onGoToDay(day) }) { Text(stringResource(R.string.goal_panel_go_to_day)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.goal_panel_close)) } },
    )
}

@Composable
private fun SourceLines(
    row: GoalRow,
    source: GoalSource,
) {
    val dates = goalDateFormat()
    val sets = SetFormatter(row.weightUnit, currentLocale(), unitLabels())
    when (source) {
        is GoalSource.OneSet -> {
            Text(stringResource(R.string.goal_panel_set, dates.format(source.set.date)))
            Text(sets.format(source.set, row.exerciseType), style = MaterialTheme.typography.bodyLarge)
        }

        is GoalSource.OneDay -> {
            Text(stringResource(R.string.goal_panel_day, dates.format(source.date)))
            source.sets.forEach { set ->
                Text(sets.format(set, row.exerciseType), style = MaterialTheme.typography.bodyLarge)
            }
            row.progress.current?.let { total ->
                val formatted = goalValueFormatter().format(total, row.type.measure, row.weightUnit, row.distanceUnit)
                Text(stringResource(R.string.goal_panel_total, formatted), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** The goal's dates: both ends, one open end, or all dates. */
@Composable
private fun windowText(
    start: LocalDate?,
    end: LocalDate?,
): String {
    val dates = goalDateFormat()
    return when {
        start != null && end != null -> {
            stringResource(R.string.goal_panel_dates_range, dates.format(start), dates.format(end))
        }

        start != null -> {
            stringResource(R.string.goal_panel_dates_from, dates.format(start))
        }

        end != null -> {
            stringResource(R.string.goal_panel_dates_until, dates.format(end))
        }

        else -> {
            stringResource(R.string.goal_panel_dates_all)
        }
    }
}

@PreviewLightDark
@Composable
private fun GoalPanelDialogPreview() {
    SetsmithTheme {
        GoalPanelDialog(previewRow(1, GoalType.ESTIMATED_ONE_REP_MAX, 98.19, 110.0, GoalState.IN_PROGRESS), {}, {})
    }
}
