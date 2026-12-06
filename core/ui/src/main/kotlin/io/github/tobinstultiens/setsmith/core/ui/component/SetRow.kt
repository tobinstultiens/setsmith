package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * One logged set in a flat list: its number, the summary text ("82.5 kg x 8"), an optional comment and a
 * trophy when it is a personal record. The caller formats [summary]; the row only lays it out.
 * The row is one tap target, at least 48 dp high, and is read out as a single item.
 *
 * With [onCommentClick] the row also has a comment icon at its end, a second 48 dp tap target that does not
 * trigger [onClick]. The icon is filled and in the accent colour when the set has a [comment] (up to three lines
 * of it are shown under the summary), and an outline otherwise.
 *
 * With [onCompletedChange] the row also has a checkbox ([isCompleted]) before the comment icon, again its own 48 dp
 * tap target that does not trigger [onClick]; TalkBack reads it as "Mark set N complete".
 *
 * With [onRecordClick] the trophy of a record set is its own 48 dp tap target (after the text, before the checkbox)
 * that does not trigger [onClick]; TalkBack reads it as [recordClickLabel] ("Record history for 5 reps"). Without it
 * the trophy is a plain mark inside the row.
 *
 * With [onLongClick] a long press on the row calls it (TalkBack offers it as [onLongClickLabel]). [trailing] is
 * drawn at the very end of the row, after the other controls (a drag handle while the sets are reordered; the
 * caller then leaves out the checkbox and the comment icon). [contentModifier] is applied to the row's single
 * merged tap target, so semantics added there (such as `moveActions`) belong to the item TalkBack reads.
 *
 * With [isError] the row is tinted with the error colour and its [comment] (which then says what is wrong, and is read
 * out with the row) is drawn in the error colour, so the problem is shown in words as well as in colour.
 *
 * A routine's planned set (EFF-04) adds a [detail] line under the summary ("then drop to 70%, 50%") and an [endMark]
 * at the end of the text in the accent colour ("@8"), read by TalkBack as [endMarkSpoken] ("target effort 8").
 */
@Composable
fun SetRow(
    number: Int,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    comment: String? = null,
    isPersonalRecord: Boolean = false,
    isSelected: Boolean = false,
    onCommentClick: (() -> Unit)? = null,
    isCompleted: Boolean = false,
    onCompletedChange: ((Boolean) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    contentModifier: Modifier = Modifier,
    isError: Boolean = false,
    onRecordClick: (() -> Unit)? = null,
    recordClickLabel: String? = null,
    detail: String? = null,
    endMark: String? = null,
    endMarkSpoken: String? = endMark,
) {
    val recordDescription = stringResource(R.string.set_row_record)
    val description =
        buildString {
            append(number).append(", ").append(summary)
            if (endMarkSpoken != null) append(", ").append(endMarkSpoken)
            if (detail != null) append(", ").append(detail)
            if (comment != null) append(", ").append(comment)
            if (isPersonalRecord) append(", ").append(recordDescription)
        }
    val rowColor = MaterialTheme.colorScheme.rowColor(isError, isSelected)
    // Controls after the text bring their own touch padding.
    val recordClick = onRecordClick.takeIf { isPersonalRecord }
    val hasControls = onCommentClick != null || onCompletedChange != null || trailing != null || recordClick != null
    val endPadding = if (hasControls) Spacing.Sm else Spacing.Lg
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(rowColor),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier =
                    Modifier
                        .weight(1f)
                        .combinedClickable(
                            role = Role.Button,
                            onClick = onClick,
                            onLongClick = onLongClick,
                            onLongClickLabel = onLongClickLabel,
                        ).heightIn(min = Spacing.MinTouchTarget)
                        .padding(start = Spacing.Lg, end = endPadding, top = Spacing.Sm, bottom = Spacing.Sm)
                        .semantics(mergeDescendants = true) {
                            contentDescription = description
                            selected = isSelected
                        }.then(contentModifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(min = Spacing.Xl),
                )
                SummaryAndComment(summary, comment, isError, Modifier.weight(1f), detail)
                if (endMark != null) {
                    Text(
                        text = endMark,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
                if (isPersonalRecord && recordClick == null) {
                    Icon(
                        imageVector = SetsmithIcons.Trophy,
                        contentDescription = recordDescription,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (recordClick != null) RecordButton(recordClickLabel ?: recordDescription, recordClick)
            if (onCompletedChange != null) CompletedCheckbox(number, isCompleted, onCompletedChange)
            if (onCommentClick != null) CommentButton(hasComment = comment != null, onClick = onCommentClick)
            trailing?.invoke()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The background of a row: a tint of the error colour for an error, the light accent when selected. */
internal fun ColorScheme.rowColor(
    isError: Boolean,
    isSelected: Boolean,
): Color =
    when {
        isError -> error.copy(alpha = ERROR_TINT_ALPHA).compositeOver(surface)
        isSelected -> primaryContainer
        else -> surface
    }

@Composable
private fun SummaryAndComment(
    summary: String,
    comment: String?,
    isError: Boolean,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    Column(modifier = modifier) {
        Text(text = summary, style = MaterialTheme.typography.bodyLarge)
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (comment != null) {
            Text(
                text = comment,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = MAX_COMMENT_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The trophy of a record set as a button of its own. TalkBack reads [label] ("Record history for 5 reps") and then the
 * trophy's own "Personal record", so the mark is still announced as what it is.
 */
@Composable
private fun RecordButton(
    label: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = label }) {
        Icon(
            imageVector = SetsmithIcons.Trophy,
            contentDescription = stringResource(R.string.set_row_record),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** The checkbox of a row, named after the set so TalkBack reads "Mark set 2 complete". */
@Composable
private fun CompletedCheckbox(
    number: Int,
    isCompleted: Boolean,
    onCompletedChange: (Boolean) -> Unit,
) {
    val description = stringResource(R.string.set_row_complete, number)
    Checkbox(
        checked = isCompleted,
        onCheckedChange = onCompletedChange,
        modifier = Modifier.semantics { contentDescription = description },
    )
}

/** The comment icon of a row: filled and in the accent colour when the set has a comment, an outline otherwise. */
@Composable
private fun CommentButton(
    hasComment: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = onClick) {
        Icon(
            imageVector = if (hasComment) SetsmithIcons.CommentFilled else SetsmithIcons.Comment,
            contentDescription =
                stringResource(if (hasComment) R.string.set_row_comment_edit else R.string.set_row_comment_add),
            tint = if (hasComment) colors.primary else colors.onSurfaceVariant,
        )
    }
}

private const val MAX_COMMENT_LINES = 3

/** How strongly an [SetRow] with an error is tinted: the error colour at 12 % over the surface. */
private const val ERROR_TINT_ALPHA = 0.12f

@PreviewLightDark
@Composable
private fun SetRowPreview() {
    SetsmithTheme {
        Surface {
            Column {
                SetRow(number = 1, summary = "80 kg x 8", onClick = {}, onCommentClick = {})
                SetRow(
                    number = 2,
                    summary = "82.5 kg x 6",
                    onClick = {},
                    comment = "Felt heavy",
                    isPersonalRecord = true,
                    onCommentClick = {},
                )
                SetRow(number = 3, summary = "82.5 kg x 5", onClick = {}, isSelected = true)
                SetRow(
                    number = 4,
                    summary = "82.5 kg x 5",
                    onClick = {},
                    onCommentClick = {},
                    isCompleted = true,
                    onCompletedChange = {},
                )
            }
        }
    }
}
