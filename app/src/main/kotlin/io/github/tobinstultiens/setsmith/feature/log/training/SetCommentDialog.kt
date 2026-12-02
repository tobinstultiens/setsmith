package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CommentText
import io.github.tobinstultiens.setsmith.core.ui.component.CommentDialog

/** The dialog to add, change or delete the comment of one set. */
@Composable
internal fun SetCommentDialog(
    dialog: SetCommentDialogUi,
    onCommentChange: (String) -> Unit,
    onCommentSave: (String) -> Unit,
    onCommentDelete: () -> Unit,
    onCommentDismiss: () -> Unit,
) {
    CommentDialog(
        title = stringResource(R.string.comment_set_title),
        fieldLabel = stringResource(R.string.comment_field_label),
        initialText = dialog.text,
        maxLength = CommentText.MAX_LENGTH,
        saveLabel = stringResource(R.string.comment_save),
        cancelLabel = stringResource(R.string.action_cancel),
        onTextChange = onCommentChange,
        onSave = onCommentSave,
        onDismiss = onCommentDismiss,
        deleteLabel = stringResource(R.string.comment_delete).takeIf { dialog.canDelete },
        onDelete = onCommentDelete.takeIf { dialog.canDelete },
    )
}
