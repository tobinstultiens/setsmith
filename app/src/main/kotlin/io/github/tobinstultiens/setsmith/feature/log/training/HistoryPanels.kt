package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.PaceUnit
import io.github.tobinstultiens.setsmith.core.domain.calc.SpeedAndPace
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTotals
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The totals of a workout, one per line. Only the totals the exercise type has are listed. */
@Composable
fun TotalsLines(
    totals: WorkoutTotals,
    formatter: HistoryFormatter,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        totals.volumeKg?.let { Line(stringResource(R.string.history_totals_volume, formatter.weight(it))) }
        totals.bestOneRepMaxKg?.let {
            Line(stringResource(R.string.history_totals_best_one_rep_max, formatter.weight(it)))
        }
        totals.weightKg?.let { Line(stringResource(R.string.history_totals_weight, formatter.weight(it))) }
        totals.reps?.let { Line(stringResource(R.string.history_totals_reps, it)) }
        totals.distanceMetres?.let { metres ->
            totals.distanceUnit?.let { unit ->
                Line(stringResource(R.string.history_totals_distance, formatter.distance(metres, unit)))
            }
        }
        totals.durationSeconds?.let { Line(stringResource(R.string.history_totals_duration, formatter.duration(it))) }
        Line(stringResource(R.string.history_totals_sets, totals.setCount))
    }
}

/**
 * The details of one set, shown under its row: the values the type records, then volume, or speed and pace, where
 * they apply, with the actions to close the details, to edit the set and to copy it to the open day ([onCopyClick]).
 * Without [onEditClick] and [onCopyClick] (the read-only exercise overview) the set can only be looked at.
 */
@Composable
fun DetailsPanel(
    details: HistoryDetails,
    type: ExerciseType,
    formatter: HistoryFormatter,
    onEditClick: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onCopyClick: (() -> Unit)? = null,
) {
    val set = details.set
    Panel(modifier) {
        if (type.hasWeight) Line(stringResource(R.string.history_detail_weight, formatter.weight(set.weightKg)))
        if (type.hasReps) Line(stringResource(R.string.history_detail_reps, set.reps))
        if (type.hasDistance) {
            Line(
                stringResource(
                    R.string.history_detail_distance,
                    formatter.distance(set.distanceMetres, set.distanceUnit),
                ),
            )
        }
        if (type.hasTime) Line(stringResource(R.string.history_detail_time, formatter.duration(set.durationSeconds)))
        details.details.volumeKg?.let { Line(stringResource(R.string.history_detail_volume, formatter.weight(it))) }
        details.details.oneRepMaxKg?.let {
            Line(stringResource(R.string.history_detail_one_rep_max, formatter.weight(it)))
        }
        if (type == ExerciseType.DISTANCE_AND_TIME) {
            val speedAndPace = details.details.speedAndPace
            if (speedAndPace == null) {
                Line(stringResource(R.string.history_detail_no_speed))
            } else {
                Line(stringResource(R.string.history_detail_speed, speedText(speedAndPace, formatter)))
                Line(stringResource(R.string.history_detail_pace, paceText(speedAndPace, formatter)))
            }
        }
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                Text(stringResource(R.string.history_close))
            }
            if (onEditClick != null) {
                TextButton(onClick = onEditClick, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                    Text(stringResource(R.string.history_edit))
                }
            }
            if (onCopyClick != null) {
                TextButton(onClick = onCopyClick, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                    Text(stringResource(R.string.history_copy_set))
                }
            }
        }
    }
}

@Composable
private fun speedText(
    value: SpeedAndPace,
    formatter: HistoryFormatter,
): String =
    stringResource(
        if (value.unit == PaceUnit.KILOMETRE) R.string.history_speed_kmh else R.string.history_speed_mph,
        formatter.number(value.speed),
    )

@Composable
private fun paceText(
    value: SpeedAndPace,
    formatter: HistoryFormatter,
): String =
    stringResource(
        if (value.unit == PaceUnit.KILOMETRE) R.string.history_pace_km else R.string.history_pace_mi,
        formatter.pace(value.paceSeconds),
    )

@Composable
internal fun Panel(
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            horizontalAlignment = Alignment.Start,
        ) {
            content()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
internal fun Line(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        overflow = TextOverflow.Ellipsis,
    )
}
