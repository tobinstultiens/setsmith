package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineNameError
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Test tags of the dialogs' fields. */
internal const val ROUTINE_NAME_TAG = "routine-name"
internal const val ROUTINE_NOTES_TAG = "routine-notes"
internal const val DAY_NAME_TAG = "routine-day-name"

/** Creates a routine or changes its name and notes; Save stores them. */
@Composable
internal fun RoutineEditorDialog(
    draft: RoutineDraftUi,
    onNameChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val name = rememberTextFieldState(draft.name)
    val notes = rememberTextFieldState(draft.notes)
    ReportChanges(name, onNameChange)
    ReportChanges(notes, onNotesChange)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (draft.isNew) R.string.routine_new_title else R.string.routine_edit_title))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                TextField(
                    state = name,
                    label = { Text(stringResource(R.string.routine_name)) },
                    isError = draft.nameError != null,
                    supportingText =
                        draft.nameError?.let {
                            {
                                Text(
                                    stringResource(
                                        when (it) {
                                            RoutineNameError.EMPTY -> R.string.routine_name_empty
                                            RoutineNameError.TAKEN -> R.string.routine_name_taken
                                        },
                                    ),
                                )
                            }
                        },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth().testTag(ROUTINE_NAME_TAG),
                )
                TextField(
                    state = notes,
                    label = { Text(stringResource(R.string.routine_notes)) },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
                    modifier = Modifier.fillMaxWidth().testTag(ROUTINE_NOTES_TAG),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = draft.canSave) { Text(stringResource(R.string.routine_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.routine_cancel)) } },
    )
}

/** Names a new day ([title] "Add day") or renames one ([title] "Rename day"); Save stores it. */
@Composable
internal fun DayNameDialog(
    title: String,
    draft: DayDraftUi,
    onNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val name = rememberTextFieldState(draft.name)
    ReportChanges(name, onNameChange)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            TextField(
                state = name,
                label = { Text(stringResource(R.string.routine_day_name)) },
                isError = draft.showError,
                supportingText =
                    if (draft.showError) {
                        (
                            {
                                Text(
                                    stringResource(R.string.routine_day_name_empty),
                                )
                            }
                        )
                    } else {
                        null
                    },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth().testTag(DAY_NAME_TAG),
            )
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = draft.canSave) { Text(stringResource(R.string.routine_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.routine_cancel)) } },
    )
}

/** Chooses one of [choices] (id to name), as "Move to another day" does. */
@Composable
internal fun ChoiceDialog(
    title: String,
    choices: List<Pair<Long, String>>,
    onChoose: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                for ((id, name) in choices) {
                    TextButton(
                        onClick = { onChoose(id) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.MinTouchTarget),
                    ) { Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth()) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.routine_cancel)) } },
    )
}

/** Hands every change of [state]'s text to [onChange]; the first call repeats the text it started with. */
@Composable
private fun ReportChanges(
    state: TextFieldState,
    onChange: (String) -> Unit,
) {
    val current by rememberUpdatedState(onChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { current(it) }
    }
}

@PreviewLightDark
@Composable
private fun RoutineEditorDialogPreview() {
    SetsmithTheme {
        Surface {
            RoutineEditorDialog(
                draft =
                    RoutineDraftUi(
                        isNew = false,
                        name = "Upper / Lower",
                        notes = "Deload every fourth week.",
                        nameError = null,
                        canSave = true,
                    ),
                onNameChange = {},
                onNotesChange = {},
                onSave = {},
                onDismiss = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun DayNameDialogPreview() {
    SetsmithTheme {
        Surface {
            DayNameDialog(
                title = "Add day",
                draft = DayDraftUi(name = "", showError = true),
                onNameChange = {},
                onSave = {},
                onDismiss = {},
            )
        }
    }
}
