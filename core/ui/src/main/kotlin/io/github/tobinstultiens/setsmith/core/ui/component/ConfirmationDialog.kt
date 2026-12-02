package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

/** Asks the user to confirm an action, for example a delete. The caller supplies all texts. */
@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}

@PreviewLightDark
@Composable
private fun ConfirmationDialogPreview() {
    SetsmithTheme {
        Surface {
            ConfirmationDialog(
                title = "Delete set?",
                message = "This cannot be undone.",
                confirmLabel = "Delete",
                dismissLabel = "Cancel",
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}
