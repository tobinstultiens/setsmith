package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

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
