package io.github.tobinstultiens.setsmith.feature.progress.records

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.WithAppFirstDayOfWeek
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private enum class RangeEnd { START, END }

/**
 * The date range of the records as a dialog opened from the calendar action of the progress bar: the two dates that
 * limit them, each a row that opens a date picker, with a button to clear it. The records change as the dates do;
 * "Done" closes the dialog.
 */
@Composable
internal fun DateRangeDialog(
    start: LocalDate?,
    end: LocalDate?,
    onStartChange: (LocalDate?) -> Unit,
    onEndChange: (LocalDate?) -> Unit,
    onDismiss: () -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf<RangeEnd?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(DATE_RANGE_DIALOG_TAG),
        title = { Text(stringResource(R.string.records_range_title)) },
        text = {
            Column {
                DateField(
                    label = stringResource(R.string.records_range_from),
                    date = start,
                    onClick = { picking = RangeEnd.START },
                    onClear = { onStartChange(null) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DateField(
                    label = stringResource(R.string.records_range_to),
                    date = end,
                    onClick = { picking = RangeEnd.END },
                    onClear = { onEndChange(null) },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.records_range_done)) } },
    )
    picking?.let { which ->
        RangeDatePicker(
            initial = if (which == RangeEnd.START) start else end,
            onPicked = { if (which == RangeEnd.START) onStartChange(it) else onEndChange(it) },
            onDismiss = { picking = null },
        )
    }
}

/** The text of the calendar action's name and of the range at a glance: "all time", "from Dec 1, 2026", ... */
@Composable
internal fun rangeSummary(
    start: LocalDate?,
    end: LocalDate?,
): String {
    val dates = dateFormat()
    return when {
        start != null && end != null -> {
            stringResource(
                R.string.records_range_between,
                dates.format(start),
                dates.format(end),
            )
        }

        start != null -> {
            stringResource(R.string.records_range_since, dates.format(start))
        }

        end != null -> {
            stringResource(R.string.records_range_until, dates.format(end))
        }

        else -> {
            stringResource(R.string.records_range_all_time)
        }
    }
}

internal const val DATE_RANGE_DIALOG_TAG = "records-date-range"

@Composable
private fun DateField(
    label: String,
    date: LocalDate?,
    onClick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth().heightIn(min = Spacing.MinTouchTarget),
    ) {
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(vertical = Spacing.Sm),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = date?.let { dateFormat().format(it) } ?: stringResource(R.string.records_range_any),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (date != null) {
            TextButton(onClick = onClear) { Text(stringResource(R.string.records_range_clear)) }
        }
    }
}

/** Material's date picker works in UTC milliseconds; this converts to and from a plain date. */
@Composable
private fun RangeDatePicker(
    initial: LocalDate?,
    onPicked: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    WithAppFirstDayOfWeek { RangeDatePickerContent(initial = initial, onPicked = onPicked, onDismiss = onDismiss) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeDatePickerContent(
    initial: LocalDate?,
    onPicked: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onPicked(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    onDismiss()
                },
            ) { Text(stringResource(R.string.records_date_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = state)
    }
}
