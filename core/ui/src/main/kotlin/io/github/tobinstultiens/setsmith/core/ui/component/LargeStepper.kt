package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A number input of an entry screen, the same everywhere: [label] above with a thin line under it, then on one
 * centred row a minus button, a large value field and a plus button. The value is typed on the keyboard or stepped by
 * [increment], never below zero, with the rules of [NumberStepperLogic] (up to two decimals, the locale's separator,
 * "." or "," accepted). [label] also names the field for TalkBack; the buttons are "Decrease Weight" and
 * "Increase Weight"; the visible label is hidden from TalkBack so it is not a stop that repeats the field's name (the
 * [note] and the [chip] stay reachable). An empty field counts as zero. The row grows with the font size instead of
 * cutting the value.
 * An optional [note] sits at the end of the label's line in small secondary type (the Track tab's drop state, EFF-03:
 * "50% of 60.0 kg", "as many as you can"); an optional [labelNote] in the same type directly after the label (the
 * Track tab's "target 8–12", EFF-07); an optional [chip] sits at the end as a small tappable pill ([LabelChip], the
 * Track tab's "Try 62.5 kg", EFF-05), and an optional [effortChip] after it ([EffortChip], EFF-07). None of them adds
 * height to the label's line, except that an [effortChip] which does not fit on it beside the label, the [labelNote]
 * and the [chip] (large fonts) goes to a line of its own under them, at the end.
 */
@Composable
fun LargeNumberStepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    increment: Double,
    label: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    chip: LabelChip? = null,
    labelNote: String? = null,
    effortChip: EffortChip? = null,
) {
    LargeStepper(
        value,
        { onValueChange(it ?: 0.0) },
        increment,
        label,
        modifier,
        LabelLineParts(note = note, labelNote = labelNote, chip = chip, effortChip = effortChip),
    )
}

/**
 * A [LargeNumberStepper] for a value that may be blank (a routine's predefined set, EFF-04): a null [value] shows
 * [blankText] (a dash) in secondary colour, and emptying the field reports null; plus and minus step a blank field
 * from zero. Everything else is as in [LargeNumberStepper].
 */
@Composable
fun OptionalLargeNumberStepper(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    increment: Double,
    label: String,
    blankText: String,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    LargeStepper(value, onValueChange, increment, label, modifier, LabelLineParts(note = note), blankText)
}

/** The two values of a [LargeRangeStepper]: what each shows and how it reports a typed and a stepped change. */
class RangeStepperValue(
    val value: Int?,
    val label: String,
    val onTyped: (Int?) -> Unit,
    val onStep: (Int) -> Unit,
)

/**
 * Two whole numbers as a range in the place of a [LargeNumberStepper] (a routine's rep range, EFF-04, mock-up
 * `docs/design/effort-drop-sets/Plan.dc.html`): [label] above with its line and [note] at its end, then on one centred
 * row [from] with its own minus and plus, [toWord] ("to"), and [to] with its minus and plus. The buttons are 48 dp
 * squares and the values 56 dp wide, so the row fits a 360 dp screen also at font scale 1.3. Each value may be blank
 * ([blankText]); typing reports [RangeStepperValue.onTyped], a button [RangeStepperValue.onStep] with -1 or 1, so the
 * caller applies its range rule to steps at once and to typed numbers when they are stored. TalkBack names each value
 * by its own label ("Fewest reps"), the buttons "Decrease Fewest reps" and "Increase Fewest reps"; the visible [label]
 * is hidden from TalkBack.
 */
@Composable
fun LargeRangeStepper(
    from: RangeStepperValue,
    to: RangeStepperValue,
    label: String,
    toWord: String,
    blankText: String,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    StepperFrame(label, modifier, LabelLineParts(note = note), spacing = Spacing.Xs) {
        RangeValue(from, blankText)
        Text(
            text = toWord,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.Xs),
        )
        RangeValue(to, blankText)
    }
}

@Composable
private fun RangeValue(
    value: RangeStepperValue,
    blankText: String,
) {
    val parts =
        rememberStepperParts(
            value.value?.toDouble(),
            { value.onTyped(it?.let(Math::round)?.toInt()) },
            blankAllowed = true,
        )
    StepButton(SetsmithIcons.Remove, stringResource(R.string.stepper_decrease, value.label), SMALL_BUTTON_WIDTH) {
        value.onStep(-1)
    }
    LargeValueField(parts, value.label, Modifier, RANGE_VALUE_WIDTH, blankText, growsWithFont = false)
    StepButton(SetsmithIcons.Add, stringResource(R.string.stepper_increase, value.label), SMALL_BUTTON_WIDTH) {
        value.onStep(1)
    }
}

/**
 * A [TimeEntry] in the position of a [LargeNumberStepper]: [label] above with a line, the hours, minutes and seconds
 * fields on one centred row below it. There is no plus and minus; the carry-over rules are those of [TimeEntry]. An
 * optional [effortChip] stands at the end of the label's line as in [LargeNumberStepper] (EFF-07).
 */
@Composable
fun LargeTimeEntry(
    seconds: Long,
    onSecondsChange: (Long) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    showHours: Boolean = true,
    effortChip: EffortChip? = null,
) {
    // The time fields are named "Hours", "Minutes" and "Seconds", so the label is the only name of the whole.
    StepperFrame(label, modifier, LabelLineParts(effortChip = effortChip), labelIsSpoken = true) {
        TimeEntry(seconds, onSecondsChange, showHours = showHours)
    }
}

@Composable
private fun LargeStepper(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    increment: Double,
    label: String,
    modifier: Modifier,
    line: LabelLineParts,
    blankText: String? = null,
) {
    val parts = rememberStepperParts(value, onValueChange, blankAllowed = blankText != null)
    StepperFrame(label, modifier, line) {
        StepButton(SetsmithIcons.Remove, stringResource(R.string.stepper_decrease, label)) { parts.stepBy(-increment) }
        LargeValueField(parts, label, Modifier.weight(1f, fill = false), VALUE_WIDTH, blankText)
        StepButton(SetsmithIcons.Add, stringResource(R.string.stepper_increase, label)) { parts.stepBy(increment) }
    }
}

/** What a label line holds besides the label: see [LargeNumberStepper]. */
private class LabelLineParts(
    val note: String? = null,
    val labelNote: String? = null,
    val chip: LabelChip? = null,
    val effortChip: EffortChip? = null,
)

/**
 * The label line (the label and the [line]'s parts) with its rule, and under it [content] on a centred row, its parts
 * [spacing] apart.
 */
@Composable
private fun StepperFrame(
    label: String,
    modifier: Modifier,
    line: LabelLineParts = LabelLineParts(),
    spacing: Dp = Spacing.Lg,
    labelIsSpoken: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        LabelLine(label, line, labelIsSpoken)
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = Spacing.Lg),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) { content() }
    }
}

/**
 * The label's line: the label and its texts at the start, the chips at the end, laid over the line and centred on it,
 * so the line is as high with and without them while their 48 dp touch targets reach over its padding. When the
 * effort chip does not fit beside the label, its note and the other chip (large fonts, a long target), it goes to a
 * line of its own under them, at the end: 48 dp high and starting under the other chip's touch target, so nothing is
 * cut and no two touch targets overlap. Start and end follow the layout direction.
 */
@Composable
private fun LabelLine(
    label: String,
    line: LabelLineParts,
    labelIsSpoken: Boolean,
) {
    Layout(
        contents =
            listOf(
                { LabelTexts(label, line, labelIsSpoken) },
                { line.chip?.let { LabelChipView(it) } },
                { line.effortChip?.let { EffortChipView(it) } },
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Lg)
                .padding(top = Spacing.Md, bottom = Spacing.Xs),
    ) { (texts, chips, efforts), constraints ->
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val chip = chips.firstOrNull()?.measure(loose)
        val effort = efforts.firstOrNull()?.measure(loose)
        val gap = Spacing.Sm.roundToPx()
        val chipRoom = chip?.let { it.width + gap } ?: 0
        val effortRoom = effort?.let { it.width + gap } ?: 0
        val textsWanted = texts.first().maxIntrinsicWidth(Constraints.Infinity)
        val oneLine = effort == null || textsWanted + chipRoom + effortRoom <= width
        // Without an effort chip the texts keep the whole width, as before EFF-07, and a chip is laid over the end.
        val textsWidth = if (effort == null) width else width - chipRoom - if (oneLine) effortRoom else 0
        val textsLine = texts.first().measure(Constraints(maxWidth = textsWidth.coerceAtLeast(0)))
        val lineHeight = textsLine.height
        // The effort chip's own line starts where the other chip's touch target ends.
        val secondTop = lineHeight + (chip?.let { ((it.height - lineHeight) / 2).coerceAtLeast(0) } ?: 0)
        val height = if (effort == null || oneLine) lineHeight else secondTop + effort.height
        layout(width, height) {
            textsLine.placeRelative(0, 0)
            var end = width
            if (effort != null && oneLine) {
                effort.placeRelative(end - effort.width, (lineHeight - effort.height) / 2)
                end -= effortRoom
            } else {
                effort?.placeRelative(width - effort.width, secondTop)
            }
            chip?.placeRelative(end - chip.width, (lineHeight - chip.height) / 2)
        }
    }
}

/** The label, then the [line]'s label note directly after it and its note at the end. */
@Composable
private fun LabelTexts(
    label: String,
    line: LabelLineParts,
    labelIsSpoken: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            // The field and the buttons carry the label already: it is not a stop of its own (as the effort
            // label of EffortChoiceRow); only the label above a time entry, which has no such field, is.
            modifier =
                Modifier.alignByBaseline().semantics {
                    if (labelIsSpoken) heading() else hideFromAccessibility()
                },
        )
        if (line.labelNote != null) {
            Text(
                text = line.labelNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
            )
        }
        if (line.note != null) {
            Text(
                text = line.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
        }
    }
}

/** A minus or plus button: a rounded block, [width] wide (64 dp) and 48 dp high. */
@Composable
private fun StepButton(
    icon: ImageVector,
    description: String,
    width: Dp = BUTTON_WIDTH,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(width = width, height = Spacing.MinTouchTarget)
                .clip(RoundedCornerShape(Spacing.BlockCorner))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * The large value: [baseWidth] wide (wider with the font size when [growsWithFont]), the number centred over an accent
 * underline; an empty field shows [blankText] when there is one.
 */
@Composable
private fun LargeValueField(
    parts: StepperParts,
    label: String,
    modifier: Modifier,
    baseWidth: Dp,
    blankText: String?,
    growsWithFont: Boolean = true,
) {
    // 132 dp, wider with the font size; the row never gives it more than what the buttons leave.
    val width = if (growsWithFont) baseWidth * LocalDensity.current.fontScale.coerceAtLeast(1f) else baseWidth
    Box(
        modifier = modifier.width(width).height(Spacing.MinTouchTarget),
        contentAlignment = Alignment.Center,
    ) {
        if (blankText != null && parts.state.text.isEmpty()) {
            Text(
                text = blankText,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().semantics { hideFromAccessibility() },
            )
        }
        BasicTextField(
            state = parts.state,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            inputTransformation = parts.sanitizer,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle =
                MaterialTheme.typography.headlineSmall.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        // Drawn over the box's own size, so the underline does not stretch the box to the row's full width.
        Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.BottomCenter) {
            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

private val BUTTON_WIDTH = 64.dp
private val VALUE_WIDTH = 132.dp

// The range's buttons and values (EFF-04): four 48 dp buttons, two 56 dp values and "to" fit 360 dp.
private val SMALL_BUTTON_WIDTH = 48.dp
private val RANGE_VALUE_WIDTH = 56.dp
