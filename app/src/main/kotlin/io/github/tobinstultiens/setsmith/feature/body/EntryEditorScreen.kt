package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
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
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryAge
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryContext
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.LargeNumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryAction
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionRow
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionStyle
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Test tag of the line with the last value, how long ago it was and the difference from the typed value. */
internal const val BODY_ENTRY_CONTEXT_TAG = "body_entry_context"

/** Test tag of the space that is kept for that line, whether it shows anything or not. */
internal const val BODY_ENTRY_CONTEXT_SLOT_TAG = "body_entry_context_slot"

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
    val onClear: () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * Adds or changes one entry (opened by a row of the Track tab or an entry of the History tab): the large stepper for
 * the value, the line with the last value, date and time, the comment, and under them Save and Clear, or Update and
 * Delete when an entry is changed. The "Last" line has its space reserved, so nothing moves when it appears.
 */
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
            OneLineTopBar(
                title = state.measurementName,
                navigationIcon = { BackButton(actions.onBack) },
                subtitle = {
                    Text(
                        text = stringResource(if (state.isNew) R.string.body_new_entry else R.string.body_edit_entry),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        },
    ) { padding ->
        val unit = state.unit
        val dateTime = state.dateTime
        if (!state.isLoading && unit != null && dateTime != null) {
            EntryForm(state, unit, dateTime, actions, { confirmDelete = true }, Modifier.padding(padding))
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
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        val unitText = unitLabel(unit)
        LargeNumberStepper(
            value = state.value,
            onValueChange = actions.onValueChange,
            increment = VALUE_INCREMENT,
            label =
                if (unitText.isBlank()) {
                    stringResource(R.string.body_value)
                } else {
                    stringResource(R.string.body_value_labeled, unitText)
                },
        )
        EntryContextSlot(state.context, unit)
        DateTimeFields(dateTime, actions.onDateChange, actions.onTimeChange)
        CommentField(state.comment, actions.onCommentChange)
        if (state.isNew) {
            PrimaryActionRow(
                first = PrimaryAction(stringResource(R.string.body_save), actions.onSave, enabled = state.canSave),
                second = PrimaryAction(stringResource(R.string.body_clear), actions.onClear, PrimaryActionStyle.Tonal),
            )
        } else {
            PrimaryActionRow(
                first = PrimaryAction(stringResource(R.string.body_update), actions.onSave, enabled = state.canSave),
                second =
                    PrimaryAction(
                        stringResource(R.string.body_delete),
                        onDeleteClick,
                        PrimaryActionStyle.Destructive,
                    ),
            )
        }
    }
}

/**
 * The place of the "Last: 81.5 kg, 3 days ago" line, with its difference from the typed value. The place is always
 * there, as high as a touch row, so the form under it keeps its position when the line appears (the first entry has no
 * earlier one) or its difference comes and goes.
 */
@Composable
private fun EntryContextSlot(
    context: EntryContext?,
    unit: ShownUnit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg)
                .testTag(BODY_ENTRY_CONTEXT_SLOT_TAG),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (context != null) EntryContextLine(context, unit)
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

/** Date and time on one row; when they do not fit (360 dp, large font) the time moves to a second row whole. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateTimeFields(
    dateTime: LocalDateTime,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (LocalTime) -> Unit,
) {
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val locale = currentLocale()
    FlowRow(
        modifier = Modifier.padding(horizontal = Spacing.Lg),
        verticalArrangement = Arrangement.Center,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.Start),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.body_date), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = { pickDate = true }) {
            Text(
                dateTime.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)),
                softWrap = false,
            )
        }
        Text(stringResource(R.string.body_time), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = { pickTime = true }) {
            Text(
                dateTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)),
                softWrap = false,
            )
        }
    }
    if (pickDate) {
        EntryDatePicker(dateTime.toLocalDate(), onPicked = onDateChange, onDismiss = { pickDate = false })
    }
    if (pickTime) {
        EntryTimePicker(dateTime.toLocalTime(), onPicked = onTimeChange, onDismiss = { pickTime = false })
    }
}

/**
 * The comment keeps its own text state, so typing is never slowed by a round trip through the ViewModel; a comment
 * that changes from outside (Clear) is written into it.
 */
@Composable
private fun CommentField(
    initial: String,
    onCommentChange: (String) -> Unit,
) {
    val text = rememberTextFieldState(initial)
    val currentOnChange by rememberUpdatedState(onCommentChange)
    LaunchedEffect(initial) {
        if (text.text.toString() != initial) text.setTextAndPlaceCursorAtEnd(initial)
    }
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { currentOnChange(it) }
    }
    TextField(
        state = text,
        label = { Text(stringResource(R.string.body_comment)) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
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
                    isNew = true,
                    measurementName = "Body Weight",
                    unit = ShownUnit(MeasurementUnit.KILOGRAMS),
                    value = 81.5,
                    dateTime = LocalDateTime.of(2026, 12, 2, 7, 30),
                    comment = "After a run",
                    canSave = true,
                    context =
                        EntryContext(82.0, EntryAge.Days(3), EntryChange(ValueDirection.DOWN, 0.5, GoalEffect.TOWARDS)),
                ),
            actions = EntryEditorActions({}, {}, {}, {}, {}, {}, {}, {}),
        )
    }
}
