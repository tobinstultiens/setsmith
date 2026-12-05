package io.github.tobinstultiens.setsmith.feature.data.export

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.WithAppFirstDayOfWeek
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Which end of the range the date picker is open for. */
private enum class RangeEnd { START, END }

/** Export workouts or body tracker entries as CSV. Stateless: everything comes from [state]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    state: ExportUiState,
    onBack: () -> Unit,
    onStartChanged: (LocalDate?) -> Unit,
    onEndChanged: (LocalDate?) -> Unit,
    onSaveClick: (ExportKind) -> Unit,
    onShareClick: (ExportKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    var picking by rememberSaveable { mutableStateOf<RangeEnd?>(null) }
    val canExport = !state.isBusy && state.isRangeValid

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.export_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            RangeSection(
                state = state,
                onPickStart = { picking = RangeEnd.START },
                onPickEnd = { picking = RangeEnd.END },
                onClearStart = { onStartChanged(null) },
                onClearEnd = { onEndChanged(null) },
            )
            FileSections(canExport = canExport, onSaveClick = onSaveClick, onShareClick = onShareClick)
            Status(state)
        }
    }

    picking?.let { end ->
        RangeDatePicker(
            initial = if (end == RangeEnd.START) state.start else state.end,
            onPicked = { if (end == RangeEnd.START) onStartChanged(it) else onEndChanged(it) },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun RangeSection(
    state: ExportUiState,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
    onClearStart: () -> Unit,
    onClearEnd: () -> Unit,
) {
    SectionHeader(stringResource(R.string.export_section_range))
    DateRow(
        label = stringResource(R.string.export_range_start),
        date = state.start,
        onClick = onPickStart,
        onClear = onClearStart,
    )
    DateRow(
        label = stringResource(R.string.export_range_end),
        date = state.end,
        onClick = onPickEnd,
        onClear = onClearEnd,
    )
    Text(
        text =
            stringResource(
                if (state.isRangeValid) R.string.export_range_hint else R.string.export_range_invalid,
            ),
        style = MaterialTheme.typography.bodyMedium,
        color = if (state.isRangeValid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    )
}

@Composable
private fun FileSections(
    canExport: Boolean,
    onSaveClick: (ExportKind) -> Unit,
    onShareClick: (ExportKind) -> Unit,
) {
    SectionHeader(stringResource(R.string.export_section_workouts))
    ActionRow(
        title = stringResource(R.string.export_workouts_save),
        summary = stringResource(R.string.export_workouts_save_summary),
        enabled = canExport,
        onClick = { onSaveClick(ExportKind.WORKOUTS) },
    )
    ActionRow(
        title = stringResource(R.string.export_workouts_share),
        summary = stringResource(R.string.export_workouts_share_summary),
        enabled = canExport,
        onClick = { onShareClick(ExportKind.WORKOUTS) },
    )

    SectionHeader(stringResource(R.string.export_section_body))
    ActionRow(
        title = stringResource(R.string.export_body_save),
        summary = stringResource(R.string.export_body_save_summary),
        enabled = canExport,
        onClick = { onSaveClick(ExportKind.BODY) },
    )
    ActionRow(
        title = stringResource(R.string.export_body_share),
        summary = stringResource(R.string.export_body_share_summary),
        enabled = canExport,
        onClick = { onShareClick(ExportKind.BODY) },
    )
}

@Composable
private fun DateRow(
    label: String,
    date: LocalDate?,
    onClick: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
            Modifier
                .fillMaxWidth()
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
                text = date?.let { dateFormat().format(it) } ?: stringResource(R.string.export_range_any),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (date != null) {
            TextButton(onClick = onClear) { Text(stringResource(R.string.export_range_clear)) }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun dateFormat(): DateTimeFormatter =
    DateTimeFormatter
        .ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(LocalConfiguration.current.locales[0])

@Composable
private fun ActionRow(
    title: String,
    summary: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** The running export with a progress bar, or the result of the last one. Announced when it changes. */
@Composable
private fun Status(state: ExportUiState) {
    val modifier =
        Modifier
            .fillMaxWidth()
            .padding(Spacing.Lg)
            .semantics { liveRegion = LiveRegionMode.Polite }
    if (state.work != null) {
        Column(modifier = modifier) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = stringResource(R.string.export_working),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = Spacing.Sm),
            )
        }
        return
    }
    val message = state.message ?: return
    val text =
        when (message) {
            is ExportMessage.Exported -> {
                if (message.rows == 0) {
                    stringResource(R.string.export_message_empty)
                } else {
                    pluralStringResource(R.plurals.export_message_done, message.rows, message.rows)
                }
            }

            ExportMessage.Failed -> {
                stringResource(R.string.export_message_failed)
            }
        }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color =
            if (message is ExportMessage.Failed) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        modifier = modifier,
    )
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
            ) { Text(stringResource(R.string.export_date_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.export_date_cancel)) } },
    ) {
        DatePicker(state = state)
    }
}

private const val DISABLED_ALPHA = 0.38f

@PreviewLightDark
@Composable
private fun ExportScreenPreview() {
    SetsmithTheme {
        ExportScreen(
            state =
                ExportUiState(
                    start = LocalDate.of(2026, 11, 1),
                    message = ExportMessage.Exported(ExportKind.WORKOUTS, 42),
                ),
            onBack = {},
            onStartChanged = {},
            onEndChanged = {},
            onSaveClick = {},
            onShareClick = {},
        )
    }
}
