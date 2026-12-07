package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership
import io.github.tobinstultiens.setsmith.shared.unitLabels

private val ExerciseLineHeight = Spacing.MinTouchTarget

/**
 * The white rounded block of the day's exercises, one line of at least 48 dp each. It shows as many whole lines as fit
 * (never a line cut in half); when some do not fit, a "+N more" line under them counts the exercises that are not in
 * view, and the lines scroll inside the block (#146).
 */
@Composable
internal fun ExerciseBlock(
    panel: DayPanelUi,
    onExerciseClick: (exerciseId: Long) -> Unit,
    modifier: Modifier,
) {
    val firstExercise = if (panel.comment != null) 1 else 0
    val itemCount = firstExercise + panel.exercises.size
    // The height of every item in px, measured as it is drawn; 0 until then.
    val heights = remember(panel.date, itemCount) { List(itemCount) { 0 }.toMutableStateList() }
    val scroll = remember(panel.date) { ScrollState(0) }
    val density = LocalDensity.current
    val moreStyle = MaterialTheme.typography.labelMedium
    // The "+N more" line's height as the type says, until it has been drawn and measured.
    var moreMeasured by remember { mutableIntStateOf(0) }
    val moreHeight = maxOf(moreMeasured, with(density) { moreLineHeight(moreStyle.lineHeight.toDp()).roundToPx() })
    BoxWithConstraints(
        modifier = modifier.padding(start = Spacing.Md, end = Spacing.Md, top = BlockPadding, bottom = BlockPadding),
    ) {
        val measured = heights.none { it == 0 }
        val visible = if (measured) DayPanelFit.visibleItems(heights, moreHeight, constraints.maxHeight) else itemCount
        val viewport = heights.take(visible).sum()
        Column(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(Spacing.BlockCorner))
                    .background(MaterialTheme.colorScheme.surface)
                    .testTag(DAY_PANEL_BLOCK_TAG),
        ) {
            Column(
                modifier =
                    Modifier
                        .let { if (visible < itemCount) it.height(with(density) { viewport.toDp() }) else it }
                        .verticalScroll(scroll),
            ) {
                BlockItems(panel, onExerciseClick) { index, height -> heights[index] = height }
            }
            if (visible < itemCount) {
                val hidden by remember(heights, firstExercise, viewport) {
                    derivedStateOf { DayPanelFit.hiddenExercises(heights, firstExercise, scroll.value, viewport) }
                }
                MoreLine(hidden, moreStyle, Modifier.onSizeChanged { moreMeasured = it.height })
            }
        }
    }
}

/** The comment, if any, and a line per exercise, each telling [onMeasured] its index and height in px. */
@Composable
private fun BlockItems(
    panel: DayPanelUi,
    onExerciseClick: (exerciseId: Long) -> Unit,
    onMeasured: (index: Int, height: Int) -> Unit,
) {
    if (panel.comment != null) {
        Text(
            text = stringResource(R.string.calendar_panel_comment, panel.comment),
            style = MaterialTheme.typography.bodyMedium,
            modifier =
                Modifier
                    .onSizeChanged { onMeasured(0, it.height) }
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        )
    }
    val firstExercise = if (panel.comment != null) 1 else 0
    val locale = LocalConfiguration.current.locales[0]
    val labels = unitLabels()
    val formatters =
        remember(locale, labels) { UnitSystem.entries.associateWith { SetFormatter(it, locale, labels) } }
    panel.exercises.forEachIndexed { index, exercise ->
        Column(Modifier.onSizeChanged { onMeasured(firstExercise + index, it.height) }) {
            if (index > 0 || panel.comment != null) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ExerciseLine(exercise, formatters.getValue(exercise.weightUnit), onExerciseClick)
        }
    }
}

/**
 * "+2 more exercises" under the lines that fit; TalkBack reads "2 more exercises not shown. Scroll the list or open the
 * day."
 */
@Composable
private fun MoreLine(
    hidden: Int,
    style: TextStyle,
    modifier: Modifier,
) {
    val description = pluralStringResource(R.plurals.calendar_panel_more_exercises_description, hidden, hidden)
    Column(modifier = modifier) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = pluralStringResource(R.plurals.calendar_panel_more_exercises, hidden, hidden),
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.Lg, vertical = MoreLinePadding)
                    .semantics { contentDescription = description }
                    .testTag(DAY_PANEL_MORE_TAG),
        )
    }
}

/** The height of the "+N more" line with its divider, for a text line of [textLine]. */
private fun moreLineHeight(textLine: Dp): Dp = DividerHeight + textLine + MoreLinePadding * 2

/**
 * The height of the panel with two single-line exercises and the "+N more" line, and with one, at the current font
 * size: what the month grid leaves free under it where it can (#146). It follows the parts of [DayPanel]: the top
 * padding, the header (the 48 dp arrows or the date and its summary line), the block with its padding, and the
 * "Open day" row.
 */
@Composable
internal fun dayPanelReserve(): DayPanelFit.PanelReserve {
    val type = MaterialTheme.typography
    return with(LocalDensity.current) {
        val header = max(Spacing.MinTouchTarget, type.titleMedium.lineHeight.toDp() + type.bodySmall.lineHeight.toDp())
        val line = max(ExerciseLineHeight, type.bodyLarge.lineHeight.toDp() + ExerciseLinePadding * 2)
        val more = moreLineHeight(type.labelMedium.lineHeight.toDp())
        val button = max(Spacing.MinTouchTarget, type.labelLarge.lineHeight.toDp() + Spacing.Sm * 2)
        val oneLine = PanelTopPadding + header + BlockPadding * 2 + line + more + button + Spacing.Sm * 2
        DayPanelFit.PanelReserve(twoLines = oneLine + DividerHeight + line, oneLine = oneLine)
    }
}

internal val PanelTopPadding = Spacing.Xs
private val BlockPadding = Spacing.Xs / 2
private val DividerHeight = 1.dp
private val MoreLinePadding = Spacing.Xs
private val ExerciseLinePadding = Spacing.Sm

/** One exercise: its name at the start, "4 sets · top 67.5 kg × 5" at the end; a tap opens its overview. */
@Composable
private fun ExerciseLine(
    exercise: CalendarExerciseUi,
    formatter: SetFormatter,
    onClick: (exerciseId: Long) -> Unit,
) {
    val superset = exercise.superset
    val membership = supersetMembership(superset)
    val label = stringResource(R.string.calendar_panel_open_exercise, exercise.name)
    val sets = pluralStringResource(R.plurals.calendar_exercise_sets, exercise.setCount, exercise.setCount)
    val summary =
        exercise.topSet?.let {
            stringResource(R.string.calendar_exercise_summary_top, sets, formatter.format(it, exercise.type))
        }
            ?: sets
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ExerciseLineHeight)
                .supersetBar(superset?.color)
                .let { if (superset != null) it.testTag(supersetBarTag(exercise.exerciseId)) else it }
                .clickable(onClickLabel = label, role = Role.Button) { onClick(exercise.exerciseId) }
                .semantics { if (membership != null) stateDescription = membership }
                // A name that wraps keeps 8 dp to the line's edges, so it never touches the block's edge (#146).
                .padding(horizontal = Spacing.Lg, vertical = ExerciseLinePadding),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = exercise.name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = SUMMARY_SIZE),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private val SUMMARY_SIZE = 13.sp
