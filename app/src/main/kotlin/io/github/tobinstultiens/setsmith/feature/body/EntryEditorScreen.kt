package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryContext
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepper
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Test tag of the line with the last value, how long ago it was and the difference from the typed value. */
internal const val BODY_ENTRY_CONTEXT_TAG = "body_entry_context"

/** Step of the plus and minus buttons, in the shown unit. */
private const val VALUE_INCREMENT = 0.1

/** The callbacks of the entry editor, grouped so the screen's signature stays readable. */
data class EntryEditorActions(
    val onBack: () -> Unit,
    val onValueChange: (Double) -> Unit,
    val onDateChange: (LocalDate) -> Unit,
    val onTimeChange: (LocalTime) -> Unit,
    val onCommentChange: (String) -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
)

/** Adds or changes one entry: its value, date and time, and comment. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorScreen(
    state: EntryEditorUiState,
    actions: EntryEditorActions,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isNew) R.string.body_new_entry else R.string.body_edit_entry))
                },
                navigationIcon = { BackButton(actions.onBack) },
                actions = {
                    if (!state.isNew) {
                        TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.body_delete)) }
                    }
                },
            )
        },
    ) { padding ->
        val unit = state.unit
        val dateTime = state.dateTime
        if (!state.isLoading && unit != null && dateTime != null) {
            EntryForm(state, unit, dateTime, actions, Modifier.padding(padding))
        }
    }
    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.body_delete_entry_title),
            message = stringResource(R.string.body_delete_entry_message),
            confirmLabel = stringResource(R.string.body_delete),
            dismissLabel = stringResource(R.string.body_cancel),
            onConfirm = {
                confirmDelete = false
                actions.onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun EntryForm(
    state: EntryEditorUiState,
    unit: ShownUnit,
    dateTime: LocalDateTime,
    actions: EntryEditorActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Text(text = state.measurementName, style = MaterialTheme.typography.titleMedium)
        state.context?.let { EntryContextLine(it, unit) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            NumberStepper(
                value = state.value,
                onValueChange = actions.onValueChange,
                increment = VALUE_INCREMENT,
                label = stringResource(R.string.body_value),
            )
            Text(text = unitLabel(unit), style = MaterialTheme.typography.bodyLarge)
        }
        DateTimeFields(dateTime, actions.onDateChange, actions.onTimeChange)
        CommentField(state.comment, actions.onCommentChange)
        Button(onClick = actions.onSave, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.body_save))
        }
    }
}

/** "Last: 81.5 kg, 3 days ago" and, while a value is typed, its difference from that: "-0.5 kg". */
@Composable
private fun EntryContextLine(
    context: EntryContext,
    unit: ShownUnit,
) {
    val last =
        stringResource(R.string.body_entry_last, valueWithUnit(context.lastValue, unit), entryAgeText(context.age))
    Row(
        modifier = Modifier.testTag(BODY_ENTRY_CONTEXT_TAG).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        // The change keeps its line; on a narrow screen or a large font it is the "Last" text that wraps.
        Text(
            text = last,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false),
        )
        context.change?.let { EntryChangeLabel(it, unit) }
    }
}

@Composable
private fun DateTimeFields(
    dateTime: LocalDateTime,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (LocalTime) -> Unit,
) {
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val locale = currentLocale()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(stringResource(R.string.body_date), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = { pickDate = true }) {
            Text(dateTime.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)))
        }
        Text(stringResource(R.string.body_time), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = { pickTime = true }) {
            Text(dateTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)))
        }
    }
    if (pickDate) {
        EntryDatePicker(dateTime.toLocalDate(), onPicked = onDateChange, onDismiss = { pickDate = false })
    }
    if (pickTime) {
        EntryTimePicker(dateTime.toLocalTime(), onPicked = onTimeChange, onDismiss = { pickTime = false })
    }
}

/** The comment keeps its own text state, so typing is never slowed by a round trip through the ViewModel. */
@Composable
private fun CommentField(
    initial: String,
    onCommentChange: (String) -> Unit,
) {
    val text = rememberTextFieldState(initial)
    val currentOnChange by rememberUpdatedState(onCommentChange)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { currentOnChange(it) }
    }
    TextField(
        state = text,
        label = { Text(stringResource(R.string.body_comment)) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@PreviewLightDark
@Composable
private fun EntryEditorScreenPreview() {
    SetsmithTheme {
        EntryEditorScreen(
            state =
                EntryEditorUiState(
                    isLoading = false,
                    isNew = false,
                    measurementName = "Body Weight",
                    unit = ShownUnit(MeasurementUnit.KILOGRAMS),
                    value = 81.5,
                    dateTime = LocalDateTime.of(2026, 12, 2, 7, 30),
                    comment = "After a run",
                    canSave = true,
                ),
            actions = EntryEditorActions({}, {}, {}, {}, {}, {}, {}),
        )
    }
}
