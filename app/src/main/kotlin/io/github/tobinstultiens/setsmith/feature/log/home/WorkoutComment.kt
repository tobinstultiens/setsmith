package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CommentText
import io.github.tobinstultiens.setsmith.core.ui.component.CommentDialog
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The comment on the day's workout, in full, above the exercises. Tapping it opens the dialog to change it. */
@Composable
internal fun WorkoutCommentRow(
    text: String,
    onClick: () -> Unit,
) {
    val label = stringResource(R.string.home_workout_comment_edit)
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Icon(
                imageVector = SetsmithIcons.CommentFilled,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The dialog to add, change or delete the comment of the selected day's workout. */
@Composable
internal fun WorkoutCommentDialog(
    dialog: WorkoutCommentDialogUi,
    onCommentChange: (String) -> Unit,
    onCommentSave: (String) -> Unit,
    onCommentDelete: () -> Unit,
    onCommentDismiss: () -> Unit,
) {
    CommentDialog(
        title = stringResource(R.string.comment_workout_title),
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
