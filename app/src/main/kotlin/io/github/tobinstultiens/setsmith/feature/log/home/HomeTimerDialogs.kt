package io.github.tobinstultiens.setsmith.feature.log.home

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeProblem
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.LocalClock
import io.github.tobinstultiens.setsmith.shared.formatTimeOfDay
import io.github.tobinstultiens.setsmith.shared.formatTimerDuration
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * Enter or correct the start and end of a day by hand. The times are picked as times of day in the device's 12 or
 * 24 hour format; the dialog says on which day each one is (an end before the start is on the next day) and what the
 * times come to (the duration, or why they cannot be saved), as the domain works it out. Which picker is open is
 * kept across rotation; the picked times are in the ViewModel's saved state.
 */
@Composable
internal fun WorkoutTimeEntryDialog(
    entry: WorkoutTimeEntryUi,
    actions: HomeTimerEntryActions,
) {
    val locale = LocalConfiguration.current.locales[0]
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        title = { Text(stringResource(R.string.timer_entry_title, transferDate(entry.date, locale))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                TimeLine(
                    label = stringResource(R.string.timer_entry_start),
                    time = entry.start,
                    day = stringResource(R.string.timer_entry_on_day, transferDate(entry.startDate, locale)),
                    onClick = { picking = PICK_START },
                )
                TimeLine(
                    label = stringResource(R.string.timer_entry_end),
                    time = entry.end,
                    day = endDay(entry),
                    onClick = { picking = PICK_END },
                )
                if (entry.stored?.isRunning == true && entry.end != null) {
                    TextButton(onClick = { actions.onEndChange(null) }) {
                        Text(stringResource(R.string.timer_entry_remove_end))
                    }
                }
                EntryStatus(entry)
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onSave, enabled = entry.canSave) {
                Text(stringResource(R.string.timer_entry_save))
            }
        },
        dismissButton = {
            Row {
                if (entry.canClear) {
                    TextButton(onClick = actions.onClear) { Text(stringResource(R.string.timer_entry_clear)) }
                }
                TextButton(onClick = actions.onDismiss) { Text(stringResource(R.string.timer_cancel)) }
            }
        },
    )
    picking?.let { which -> EntryPicker(which, entry, actions, onDone = { picking = null }) }
}

/** On which day the end is, or that a running timer keeps running without one. */
@Composable
private fun endDay(entry: WorkoutTimeEntryUi): String? {
    val locale = LocalConfiguration.current.locales[0]
    return when {
        entry.end == null && entry.stored?.isRunning == true -> {
            stringResource(R.string.timer_entry_keeps_running)
        }

        entry.end == null -> {
            null
        }

        entry.endsNextDay -> {
            stringResource(R.string.timer_entry_next_day, transferDate(entry.startDate.plusDays(1), locale))
        }

        else -> {
            stringResource(R.string.timer_entry_on_day, transferDate(entry.startDate, locale))
        }
    }
}

/** The picker of the start ([PICK_START]) or the end, starting at the time the dialog shows. */
@Composable
private fun EntryPicker(
    which: String,
    entry: WorkoutTimeEntryUi,
    actions: HomeTimerEntryActions,
    onDone: () -> Unit,
) {
    if (which == PICK_START) {
        TimeOfDayPicker(
            time = entry.start ?: LocalTime.NOON,
            onPicked = actions.onStartChange,
            onDismiss = onDone,
        )
    } else {
        TimeOfDayPicker(
            time = entry.end ?: entry.start ?: LocalTime.NOON,
            onPicked = actions.onEndChange,
            onDismiss = onDone,
        )
    }
}

private const val PICK_START = "start"
private const val PICK_END = "end"

@Composable
private fun TimeLine(
    label: String,
    time: LocalTime?,
    day: String?,
    onClick: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (day != null) {
                Text(
                    day,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        TextButton(onClick = onClick) {
            Text(time?.let { formatTimeOfDay(it) } ?: stringResource(R.string.timer_entry_choose))
        }
    }
}

/** The duration the times come to, or why they cannot be saved, or why the last save did not happen. */
@Composable
private fun EntryStatus(entry: WorkoutTimeEntryUi) {
    val locale = LocalConfiguration.current.locales[0]
    val failure = entry.failure
    val problem = entry.problem
    val duration = entry.duration
    val (text, isError) =
        when {
            failure == TimerMessage.CHANGED -> {
                stringResource(R.string.timer_entry_changed) to true
            }

            failure == TimerMessage.OTHER_RUNNING -> {
                stringResource(R.string.timer_entry_other_running) to true
            }

            problem != null -> {
                stringResource(problem.text()) to true
            }

            duration != null -> {
                stringResource(R.string.timer_entry_duration, formatTimerDuration(duration, locale)) to
                    false
            }

            else -> {
                stringResource(R.string.timer_entry_hint) to false
            }
        }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

private fun WorkoutTimeProblem.text(): Int =
    when (this) {
        WorkoutTimeProblem.END_MISSING -> R.string.timer_entry_end_missing
        WorkoutTimeProblem.TOO_LONG -> R.string.timer_entry_too_long
        WorkoutTimeProblem.END_BEFORE_START -> R.string.timer_entry_end_before_start
        WorkoutTimeProblem.IN_FUTURE -> R.string.timer_entry_in_future
    }

/** A time of day, in the device's 12 or 24 hour format. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeOfDayPicker(
    time: LocalTime,
    onPicked: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val state =
        rememberTimePickerState(
            initialHour = time.hour,
            initialMinute = time.minute,
            is24Hour = DateFormat.is24HourFormat(LocalContext.current),
        )
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(
                onClick = {
                    onPicked(LocalTime.of(state.hour, state.minute))
                    onDismiss()
                },
            ) { Text(stringResource(R.string.timer_entry_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.timer_cancel)) } },
    )
}

@PreviewLightDark
@Composable
private fun WorkoutTimeEntryDialogPreview() {
    val date = LocalDate.of(2026, 12, 1)
    val start = TimePoint(Instant.parse("2026-12-01T22:40:00Z"), ZoneOffset.ofHours(1))
    SetsmithTheme {
        CompositionLocalProvider(
            LocalClock provides Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC),
        ) {
            WorkoutTimeEntryDialog(
                WorkoutTimeEntryUi(
                    date = date,
                    startDate = date,
                    start = LocalTime.of(23, 40),
                    end = LocalTime.of(0, 55),
                    stored = WorkoutTime(date, start),
                    endsNextDay = true,
                    duration = Duration.ofMinutes(75),
                ),
                HomeTimerEntryActions(),
            )
        }
    }
}
