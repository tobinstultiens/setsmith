package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnTexts
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.core.ui.theme.plannedColor

/**
 * One logged set in columns, never as running text: a comment marker, the optional set [number], value 1 and value 2
 * end-aligned each with its unit in small type, the effort marker, a record mark. [texts] come from
 * `SetColumnFormatter` and [widths] from `SetColumnWidths.of(...).withTexts(...)`, one per list, so the rows of a list
 * line up. An exercise type with one value has only the second column ([SetColumnTexts.first] is null). Units and
 * marks stay at most 1.3 times their size.
 *
 * A text is never cut or wrapped inside itself (issue 173). When the number, the values and the mark do not fit on one
 * line beside the row's controls, the line gives way in this order: the gaps close (the number only as wide as itself
 * with 4 dp after it, 8 dp before value 2), then value 2 and the mark go to a second line, end-aligned under value 1,
 * then value 1 goes to a line of its own under the number. The controls stay on the first line. The list's widest texts
 * decide ([SetColumnWidths.withTexts]), so all its rows give way alike and their columns still line up.
 *
 * With [SetColumnsHeight.Dense] the row is 32 dp and not tappable: the comment marker and the record mark are plain
 * icons, and [onClick], [onCommentClick], [onCompletedChange], [onRecordClick], [onLongClick] and [trailing] are
 * ignored. With [SetColumnsHeight.Touch] it is at least 48 dp: [onClick] is the row (which [isSelected] tints),
 * [onLongClick] a long press (TalkBack offers it as [onLongClickLabel]), and the controls around the text keep their
 * own 48 dp targets that do not call [onClick]:
 * - [onCommentClick] makes the comment marker at the start a button (an outline, or filled and in the accent colour
 *   when the set has a [comment]) named after its set, "Add comment to set 2", "Edit comment of drop of set 2";
 * - [onRecordClick] makes the record mark of a [isPersonalRecord] set a button named [recordClickLabel] (it does not
 *   say "Personal record" again: the row's description does);
 * - [onCompletedChange] adds a checkbox ([isCompleted], "Mark set N complete" for TalkBack) after the record mark;
 * - [trailing] ends the row (a drag handle while sets are reordered).
 *
 * A set with a [comment] shows the marker; the text under the row only with [showComment] (up to three lines), and in
 * the error colour with [isError], which also tints the row (a set of a routine review that misses a value: the
 * comment says what). The row is read by TalkBack as one item, "4, 62.5 kg, 8 reps, effort 8, Felt heavy, Personal
 * record"; [contentModifier] is applied to that item, so semantics such as `moveActions` belong to it. The controls
 * are separate items, as in [SetRow].
 *
 * The [effort] of the set (EFF-02) is the marker "@8" after the values, in small type in the accent colour, read as
 * "effort 8". Its column is there only when [widths] has one ([SetColumnWidths.withEffort]), so every row of a list
 * lines up whether its set has an effort or not, and a list without any effort gives the values all the room; a
 * caller whose "Track effort" is off gives no effort and no column.
 *
 * A drop ([isDrop], EFF-03) is shown under its set: an arrow "↳" where the set number is (also in a list without
 * numbers), the word "drop" in the effort marker's column (a list with drops asks for it, [SetColumnWidths.withMarks]),
 * and a slightly tinted background. [number] is then the number of its set: TalkBack reads "drop of set 3, 30 kg, 10
 * reps". A drop never shows a record mark or an effort, and with [onCompletedChange] it gets an empty place instead of
 * a checkbox, so its values line up with the rows around it: the set's tick stands for the chain.
 *
 * A planned set ([isPlanned], EFF-06: a routine put it on the day and it is not done yet) has its number and values
 * in the theme's planned grey ([plannedColor]; `onSurfaceVariant` while [isSelected]) and in italics, so it is told
 * apart from a done set by more than colour, and TalkBack reads
 * "planned" after its number: "3, planned, 60 kg, 8 reps". It shows no record mark. A planned drop (EFF-04) shows its
 * [dropPercent] ("50%") in the place of the word "drop", also read out.
 */
@Composable
fun SetColumnsRow(
    texts: SetColumnTexts,
    widths: SetColumnWidths,
    modifier: Modifier = Modifier,
    height: SetColumnsHeight = SetColumnsHeight.Touch,
    number: Int? = null,
    comment: String? = null,
    showComment: Boolean = false,
    isPersonalRecord: Boolean = false,
    effort: Effort? = null,
    isDrop: Boolean = false,
    isPlanned: Boolean = false,
    isSelected: Boolean = false,
    isError: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    onCommentClick: (() -> Unit)? = null,
    onRecordClick: (() -> Unit)? = null,
    recordClickLabel: String? = null,
    isCompleted: Boolean = false,
    onCompletedChange: ((Boolean) -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    contentModifier: Modifier = Modifier,
    dropPercent: Int? = null,
) {
    val recordDescription = stringResource(R.string.set_row_record)
    // A drop holds no record and no effort of its own (EFF-01); a planned set counts nowhere (EFF-06).
    val isRecord = isPersonalRecord && !isDrop && !isPlanned
    val marks = rowMarks(number, effort, isDrop, isPlanned, dropPercent, widths)
    val description =
        rowDescription(marks.lead, texts, marks.spoken, comment, recordDescription.takeIf { isRecord })
    val look = RowLook(isError, isDrop, plannedTextColor(isPlanned, isSelected))
    val values = RowValues(texts, widths, marks.start, marks.mark, comment.takeIf { showComment }, look)
    val merged =
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = description
            selected = isSelected
        }
    val background =
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.setRowColor(isError, isSelected, isDrop))
    Column(modifier = modifier.fillMaxWidth()) {
        if (height == SetColumnsHeight.Dense) {
            Row(
                modifier =
                    background
                        .height(IntrinsicSize.Min)
                        .heightIn(min = Spacing.DenseRow)
                        .then(merged)
                        .then(contentModifier),
                verticalAlignment = Alignment.Top,
            ) {
                MarkSlot(Spacing.DenseRow) { if (comment != null) PlainMark(SetsmithIcons.CommentFilled) }
                ValueColumns(Modifier.weight(1f), values, Spacing.DenseRow)
                MarkSlot(Spacing.DenseRow) { if (isRecord) PlainMark(SetsmithIcons.Trophy) }
            }
        } else {
            val click = rowClick(onClick, onLongClick, onLongClickLabel)
            Row(
                modifier = background.height(IntrinsicSize.Min).heightIn(min = Spacing.MinTouchTarget),
                verticalAlignment = Alignment.Top,
            ) {
                CommentSlot(comment != null, onCommentClick, commentButtonLabel(number, isDrop, comment != null))
                ValueColumns(
                    Modifier
                        .weight(1f)
                        .then(click ?: Modifier)
                        .then(merged)
                        .then(contentModifier),
                    values,
                    Spacing.MinTouchTarget,
                )
                RecordSlot(isRecord, onRecordClick, recordClickLabel ?: recordDescription)
                if (onCompletedChange != null) CompletedSlot(isDrop, number, isCompleted, onCompletedChange)
                trailing?.invoke()
            }
        }
    }
}

/**
 * What TalkBack reads for a row: "4, 62.5 kg, 8 reps, effort 8, Felt heavy, Personal record"; [lead] is the set number
 * or what stands for it ("drop of set 3").
 */
private fun rowDescription(
    lead: String?,
    texts: SetColumnTexts,
    effort: String?,
    comment: String?,
    record: String?,
): String =
    listOfNotNull(lead, texts.first?.spoken, texts.second.spoken, effort, comment, record)
        .joinToString(", ")

/**
 * What the middle of a row shows: the texts, what stands at the start ([start]: the set number, the arrow of a drop,
 * or null), the mark of the effort column ([effortMark]: "@8", "drop", or null), the comment text (only when
 * [commentText] is not null) and how the row is drawn ([look]).
 */
internal class RowValues(
    val texts: SetColumnTexts,
    val widths: SetColumnWidths,
    val start: String?,
    val effortMark: String?,
    val commentText: String?,
    val look: RowLook,
) {
    val isError: Boolean get() = look.isError
    val isDrop: Boolean get() = look.isDrop
    val planned: Color? get() = look.planned
    val isPlanned: Boolean get() = look.planned != null
}

/**
 * A set that misses a value ([isError]), a drop ([isDrop]) or a planned set, drawn in the colour [planned] (EFF-06;
 * null for a done set).
 */
internal class RowLook(
    val isError: Boolean,
    val isDrop: Boolean,
    val planned: Color?,
)

/**
 * The colour of a planned set's number, values and units, or null for a done set: the theme's [plannedColor], and on
 * the selected tint, where that grey has too little contrast, `onSurfaceVariant`.
 */
@Composable
private fun plannedTextColor(
    isPlanned: Boolean,
    isSelected: Boolean,
): Color? =
    when {
        !isPlanned -> null
        isSelected -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> plannedColor
    }

/** The end slot of a touch row: the record button, a plain mark for a record without an action, or empty. */
@Composable
private fun RecordSlot(
    isPersonalRecord: Boolean,
    onRecordClick: (() -> Unit)?,
    label: String,
) {
    when {
        isPersonalRecord && onRecordClick != null -> RecordButton(label, onRecordClick)
        else -> MarkSlot(Spacing.MinTouchTarget) { if (isPersonalRecord) PlainMark(SetsmithIcons.Trophy) }
    }
}

/**
 * The values (and under them the comment text) between the two end slots. The slots sit at the top of the row, and the
 * first line of [SetValueLine] is at least [lineHeight] high (the height of a slot), so the marker, the record mark and
 * that first line stand side by side also when a comment text makes the row taller. When the values do not fit one
 * line, value 2 and the mark (and at the most value 1) go to lines under the first, by the rule of [SetValueLine]; the
 * comment text goes under all of them.
 */
@Composable
private fun ValueColumns(
    modifier: Modifier,
    values: RowValues,
    lineHeight: Dp,
) {
    val comment = values.commentText
    Column(modifier = modifier.fillMaxHeight()) {
        SetValueLine(values, lineHeight)
        if (comment != null) {
            Text(
                text = comment,
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (values.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = MAX_COMMENT_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier.padding(
                        start = if (values.start != null) Spacing.Xl + Spacing.Sm else 0.dp,
                        bottom = Spacing.Xs,
                    ),
            )
        }
    }
}

@Composable
private fun MarkSlot(
    width: Dp,
    content: @Composable () -> Unit,
) {
    Box(modifier = Modifier.size(width), contentAlignment = Alignment.Center) { content() }
}

/** An icon that only shows a state (the set has a comment, the set is a record); the row's description says it. */
@Composable
private fun PlainMark(icon: ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(MARK_SIZE),
    )
}

/** The start slot of a touch row: a 48 dp comment button, or the plain marker when the row has none. */
@Composable
private fun CommentSlot(
    hasComment: Boolean,
    onCommentClick: (() -> Unit)?,
    label: String,
) {
    if (onCommentClick == null) {
        MarkSlot(Spacing.MinTouchTarget) { if (hasComment) PlainMark(SetsmithIcons.CommentFilled) }
        return
    }
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = onCommentClick) {
        Icon(
            imageVector = if (hasComment) SetsmithIcons.CommentFilled else SetsmithIcons.Comment,
            contentDescription = label,
            tint = if (hasComment) colors.primary else colors.onSurfaceVariant,
        )
    }
}

/**
 * The trophy of a record set as a button of its own; TalkBack reads [label] ("Record history for 5 reps"). The
 * trophy has no name of its own: the row's description already says "Personal record", once.
 */
@Composable
private fun RecordButton(
    label: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = label }) {
        Icon(
            imageVector = SetsmithIcons.Trophy,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

private const val MAX_COMMENT_LINES = 3

private val MARK_SIZE = 18.dp
