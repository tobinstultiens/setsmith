package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The notes action of the top bar (EXR-03): a filled sheet in the primary colour, announced as having notes, when the
 * exercise has notes or a link; an outlined sheet otherwise.
 */
@Composable
internal fun NotesAction(
    hasNotesOrLink: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        if (hasNotesOrLink) {
            Icon(
                SetsmithIcons.NotesFilled,
                contentDescription = stringResource(R.string.training_notes_show_filled),
                tint = MaterialTheme.colorScheme.primary,
            )
        } else {
            Icon(
                SetsmithIcons.Notes,
                contentDescription = stringResource(R.string.training_notes_show),
                tint = LocalContentColor.current,
            )
        }
    }
}

/**
 * The notes panel (a bottom sheet): the exercise's notes as selectable text and its link with "Open link"; "Edit"
 * changes both in place, with the link checked as in the exercise editor. When no app can open the link the panel says
 * so instead. A stored link that may not be opened ([TrainingUiState.canOpenExerciseLink] is false, as for a `file:`
 * address from a restored backup) is shown as plain text with a note and has no "Open link".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotesPanelSheet(
    notes: String,
    link: String,
    canOpenLink: Boolean,
    panel: NotesPanelUi,
    actions: TrainingNotesActions,
) {
    ModalBottomSheet(
        onDismissRequest = actions.onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            // The header has its own padding and a full-width divider, like the other sheets.
            SectionHeader(stringResource(R.string.training_notes_title))
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
                verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                if (panel.isEditing) {
                    NotesEditor(panel, actions)
                } else {
                    NotesReader(notes, link, canOpenLink, actions)
                }
            }
        }
    }
}

/** The notes panel of the training screen: the exercise's notes and link from [state]. */
@Composable
internal fun TrainingNotesSheet(
    state: TrainingUiState,
    panel: NotesPanelUi,
    actions: TrainingNotesActions,
) {
    NotesPanelSheet(
        notes = state.exerciseNotes,
        link = state.exerciseLink,
        canOpenLink = state.canOpenExerciseLink,
        panel = panel,
        actions = actions,
    )
}

@Composable
private fun NotesReader(
    notes: String,
    link: String,
    canOpenLink: Boolean,
    actions: TrainingNotesActions,
) {
    // Reset when the link changes; kept across rotation.
    var linkFailed by rememberSaveable(link) { mutableStateOf(false) }
    if (notes.isEmpty() && link.isEmpty()) {
        Text(
            stringResource(R.string.training_notes_none),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            if (notes.isNotEmpty()) Text(notes, style = MaterialTheme.typography.bodyLarge)
            if (link.isNotEmpty()) {
                Text(
                    link,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (canOpenLink) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
    if (link.isNotEmpty() && !canOpenLink) {
        Text(
            stringResource(R.string.training_notes_link_cannot_open),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (canOpenLink) {
        OutlinedButton(
            onClick = { linkFailed = !actions.onOpenLink(link) },
            modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(stringResource(R.string.training_notes_open_link))
        }
        if (linkFailed) {
            Text(
                stringResource(R.string.training_notes_link_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = actions.onClose) { Text(stringResource(R.string.training_notes_close)) }
        Button(onClick = actions.onEdit) { Text(stringResource(R.string.training_notes_edit)) }
    }
}

@Composable
private fun NotesEditor(
    panel: NotesPanelUi,
    actions: TrainingNotesActions,
) {
    val notes = rememberTextFieldState(panel.notes)
    val link = rememberTextFieldState(panel.link)
    val onNotesChange by rememberUpdatedState(actions.onNotesChange)
    val onLinkChange by rememberUpdatedState(actions.onLinkChange)
    LaunchedEffect(notes) { snapshotFlow { notes.text.toString() }.collect { onNotesChange(it) } }
    LaunchedEffect(link) { snapshotFlow { link.text.toString() }.collect { onLinkChange(it) } }
    TextField(
        state = notes,
        label = { Text(stringResource(R.string.exercise_notes)) },
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 8),
        modifier = Modifier.fillMaxWidth(),
    )
    TextField(
        state = link,
        label = { Text(stringResource(R.string.exercise_link)) },
        isError = panel.linkError != null,
        supportingText = { Text(stringResource(panel.linkError?.message() ?: R.string.exercise_link_hint)) },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = actions.onClose) { Text(stringResource(R.string.action_cancel)) }
        Button(onClick = actions.onSave, enabled = panel.canSave) {
            Text(stringResource(R.string.training_notes_save))
        }
    }
}

/** The message of a refused link; the same as the exercise editor's. */
private fun LinkError.message(): Int =
    when (this) {
        LinkError.NOT_WEB -> R.string.exercise_link_not_web
        LinkError.MALFORMED -> R.string.exercise_link_malformed
    }

@PreviewLightDark
@Composable
private fun NotesPanelPreview() {
    SetsmithTheme {
        NotesPanelSheet(
            notes = "Elbows tucked\nPause on the chest",
            link = "https://example.com",
            canOpenLink = true,
            panel = NotesPanelUi(),
            actions = TrainingNotesActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun NotesPanelLinkCannotOpenPreview() {
    SetsmithTheme {
        NotesPanelSheet(
            notes = "",
            link = "file:///sdcard/video.mp4",
            canOpenLink = false,
            panel = NotesPanelUi(),
            actions = TrainingNotesActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun NotesActionPreview() {
    SetsmithTheme {
        Row {
            NotesAction(hasNotesOrLink = false, onClick = {})
            NotesAction(hasNotesOrLink = true, onClick = {})
        }
    }
}
