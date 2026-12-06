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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnText
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnTexts
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.core.ui.theme.plannedColor

/**
 * One logged set in columns, never as running text: a comment marker, the optional set [number], value 1 and value 2
 * right-aligned each with its unit in small type, the effort marker, a record mark. [texts] come from
 * `SetColumnFormatter` and [widths] from `SetColumnWidths.of`, one per list, so the rows of a list line up. An exercise type with one value has only
 * the second column ([SetColumnTexts.first] is null). Text never wraps or is cut off; units stay at most 1.3 times
 * their size so two values, a set number and the two 48 dp controls fit a 320 dp row at the largest font size.
 *
 * With [SetColumnsHeight.Dense] the row is 32 dp and not tappable: the comment marker and the record mark are plain
 * icons, and [onClick], [onCommentClick], [onCompletedChange], [onRecordClick], [onLongClick] and [trailing] are
 * ignored. With [SetColumnsHeight.Touch] it is at least 48 dp: [onClick] is the row (which [isSelected] tints),
 * [onLongClick] a long press (TalkBack offers it as [onLongClickLabel]), and the controls around the text keep their
 * own 48 dp targets that do not call [onClick]:
 * - [onCommentClick] makes the comment marker at the start a button (an outline, or filled and in the accent colour
 *   when the set has a [comment]);
 * - [onRecordClick] makes the record mark of a [isPersonalRecord] set a button named [recordClickLabel];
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
    val effortTexts = effortTexts(effort.takeUnless { isDrop }, widths)
    val drop = if (isDrop) dropTexts(number) else null
    val planned = stringResource(R.string.set_row_planned).takeIf { isPlanned }
    val percent =
        dropPercent?.takeIf { isDrop && isPlanned }?.let { stringResource(R.string.set_row_drop_percent, it) }
    val lead = listOfNotNull(drop?.lead ?: number?.toString(), planned).joinToString(", ").ifEmpty { null }
    val description =
        rowDescription(lead, texts, percent ?: effortTexts?.spoken, comment, recordDescription.takeIf { isRecord })
    val start = drop?.arrow ?: number?.toString()
    val mark = percent ?: drop?.mark ?: effortTexts?.mark
    val look = RowLook(isError, isDrop, plannedTextColor(isPlanned, isSelected))
    val values = RowValues(texts, widths, start, mark, comment.takeIf { showComment }, look)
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
                CommentSlot(comment != null, onCommentClick)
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
private class RowValues(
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
private class RowLook(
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
 * line of values is [lineHeight] high (the height of a slot), so the marker, the values and the record mark are on
 * one line also when a comment text makes the row taller; the comment text goes under that line.
 */
@Composable
private fun ValueColumns(
    modifier: Modifier,
    values: RowValues,
    lineHeight: Dp,
) {
    val number = values.start
    val comment = values.commentText
    val texts = values.texts
    val widths = values.widths
    val isError = values.isError
    Column(modifier = modifier.fillMaxHeight()) {
        Row(modifier = Modifier.heightIn(min = lineHeight), verticalAlignment = Alignment.CenterVertically) {
            if (number != null) {
                // The arrow glyph is drawn small in the body font: a larger size makes it about as tall as a number.
                val startStyle =
                    if (values.isDrop) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium
                Text(
                    text = number,
                    style = startStyle,
                    color = values.planned ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = if (values.isPlanned) FontStyle.Italic else FontStyle.Normal,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.widthIn(min = Spacing.Xl).padding(end = Spacing.Sm),
                )
            }
            Value(texts.first, widths.firstUnit, minNumber = null, values.planned, Modifier.weight(1f))
            Value(
                texts.second,
                widths.secondUnit,
                minNumber = widths.secondNumber,
                planned = values.planned,
                modifier = Modifier.padding(start = Spacing.Md),
            )
            if (widths.effort.value > 0f) EffortMark(values.effortMark, widths.effort, MAX_UNIT_FONT_SCALE)
        }
        if (comment != null) {
            Text(
                text = comment,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = MAX_COMMENT_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier.padding(
                        start = if (number != null) Spacing.Xl + Spacing.Sm else 0.dp,
                        bottom = Spacing.Xs,
                    ),
            )
        }
    }
}

/**
 * One value: its number right-aligned, then its unit in small type. An absent value leaves the space empty. A value of
 * a planned set is in its colour [planned] (null for a done set) and in italics.
 */
@Composable
private fun Value(
    text: SetColumnText?,
    unitWidth: TextUnit,
    minNumber: TextUnit?,
    planned: Color?,
    modifier: Modifier,
) {
    val fontStyle = if (planned != null) FontStyle.Italic else FontStyle.Normal
    val density = LocalDensity.current
    val unitDensity = Density(density.density, density.fontScale.coerceAtMost(MAX_UNIT_FONT_SCALE))
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        // The number is right-aligned in the space before its unit: the first column's number takes what is left.
        val numberModifier =
            if (minNumber == null) Modifier.weight(1f) else Modifier.widthIn(min = with(density) { minNumber.toDp() })
        Text(
            text = text?.number.orEmpty(),
            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
            color = planned ?: Color.Unspecified,
            fontStyle = fontStyle,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = numberModifier,
        )
        val unit = text?.unit.orEmpty()
        if (unit.isNotEmpty() || unitWidth.value > 0f) {
            CompositionLocalProvider(LocalDensity provides unitDensity) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.bodySmall,
                    color = planned ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = fontStyle,
                    maxLines = 1,
                    softWrap = false,
                    modifier =
                        Modifier
                            .padding(start = Spacing.Xs)
                            .widthIn(min = with(unitDensity) { unitWidth.toDp() }),
                )
            }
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
) {
    if (onCommentClick == null) {
        MarkSlot(Spacing.MinTouchTarget) { if (hasComment) PlainMark(SetsmithIcons.CommentFilled) }
        return
    }
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = onCommentClick) {
        Icon(
            imageVector = if (hasComment) SetsmithIcons.CommentFilled else SetsmithIcons.Comment,
            contentDescription =
                stringResource(if (hasComment) R.string.set_row_comment_edit else R.string.set_row_comment_add),
            tint = if (hasComment) colors.primary else colors.onSurfaceVariant,
        )
    }
}

/** The trophy of a record set as a button of its own; TalkBack reads [label] and then the trophy's own name. */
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

private const val MAX_COMMENT_LINES = 3

/** Units are small type already: they follow the font size only up to this factor. */
private const val MAX_UNIT_FONT_SCALE = 1.3f

private const val TABULAR_FIGURES = "tnum"

private val MARK_SIZE = 18.dp
