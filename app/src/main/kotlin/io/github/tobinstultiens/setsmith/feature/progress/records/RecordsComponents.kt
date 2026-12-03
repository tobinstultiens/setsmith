package io.github.tobinstultiens.setsmith.feature.progress.records

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.UnitLabels
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

private enum class RangeEnd { START, END }

/** The two dates that limit the records, each a row that opens a date picker, with a button to clear it. */
@Composable
internal fun DateRangeSection(
    start: LocalDate?,
    end: LocalDate?,
    onStartChange: (LocalDate?) -> Unit,
    onEndChange: (LocalDate?) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf<RangeEnd?>(null) }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        DateField(
            label = stringResource(R.string.records_range_from),
            date = start,
            onClick = { picking = RangeEnd.START },
            onClear = { onStartChange(null) },
            modifier = Modifier.weight(1f),
        )
        DateField(
            label = stringResource(R.string.records_range_to),
            date = end,
            onClick = { picking = RangeEnd.END },
            onClear = { onEndChange(null) },
            modifier = Modifier.weight(1f),
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    picking?.let { which ->
        RangeDatePicker(
            initial = if (which == RangeEnd.START) start else end,
            onPicked = { if (which == RangeEnd.START) onStartChange(it) else onEndChange(it) },
            onDismiss = { picking = null },
        )
    }
}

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
        modifier =
            modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Spacing.Lg),
    ) {
        Column(modifier = Modifier.padding(vertical = Spacing.Sm)) {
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeDatePicker(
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
