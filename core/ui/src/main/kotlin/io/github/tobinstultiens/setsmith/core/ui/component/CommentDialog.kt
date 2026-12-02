package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

/**
 * A dialog with a multi-line text field for a plain-text comment, with Save and Cancel and, when [onDelete] is
 * given (the comment exists), Delete. The caller supplies all texts and the length limit.
 *
 * The field starts with [initialText]. It keeps what is typed across rotation by itself; every change is also
 * reported to [onTextChange], so the caller can keep the draft in its saved state and give it back as
 * [initialText] when the dialog is restored. [onSave] gets the text as it is in the field, untrimmed: the rule for
 * what is stored is the caller's.
 */
@Composable
fun CommentDialog(
    title: String,
    fieldLabel: String,
    initialText: String,
    maxLength: Int,
    saveLabel: String,
    cancelLabel: String,
    onTextChange: (String) -> Unit,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    deleteLabel: String? = null,
    onDelete: (() -> Unit)? = null,
) {
    val state = rememberTextFieldState(initialText)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect(onTextChange)
    }
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                state = state,
                label = { Text(fieldLabel) },
                inputTransformation = InputTransformation.maxLength(maxLength),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 8),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                supportingText = { Text("${state.text.length} / $maxLength") },
            )
        },
        confirmButton = { TextButton(onClick = { onSave(state.text.toString()) }) { Text(saveLabel) } },
        dismissButton = {
            Row {
                if (deleteLabel != null && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(deleteLabel, color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(cancelLabel) }
            }
        },
    )
}

@PreviewLightDark
@Composable
private fun CommentDialogPreview() {
    SetsmithTheme {
        Surface {
            CommentDialog(
                title = "Set comment",
                fieldLabel = "Comment",
                initialText = "Felt easy\nLeft shoulder sore",
                maxLength = 1000,
                saveLabel = "Save",
                cancelLabel = "Cancel",
                onTextChange = {},
                onSave = {},
                onDismiss = {},
                deleteLabel = "Delete",
                onDelete = {},
            )
        }
    }
}
