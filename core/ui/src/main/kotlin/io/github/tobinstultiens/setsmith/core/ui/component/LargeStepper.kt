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
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A number input of an entry screen, the same everywhere: [label] above with a thin line under it, then on one
 * centred row a minus button, a large value field and a plus button. The value is typed on the keyboard or stepped by
 * [increment], never below zero, with the rules of [NumberStepperLogic] (up to two decimals, the locale's separator,
 * "." or "," accepted). [label] also names the field for TalkBack; the buttons are "Decrease Weight" and
 * "Increase Weight". An empty field counts as zero. The row grows with the font size instead of cutting the value.
 * An optional [note] sits at the end of the label's line in small secondary type (the Track tab's drop state, EFF-03:
 * "50% of 60.0 kg", "as many as you can"); an optional [chip] sits there as a small tappable pill ([LabelChip], the
 * Track tab's "Try 62.5 kg", EFF-05). Neither adds height to the label's line.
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
) {
    LargeStepper(value, { onValueChange(it ?: 0.0) }, increment, label, modifier, note, chip = chip)
}

/**
 * A small action at the end of a [LargeNumberStepper]'s label line (EFF-05, board
 * `docs/design/effort-drop-sets/Main.dc.html`): [text] ("Try 62.5 kg") in `labelMedium` and the accent colour on a
 * fully rounded `primaryContainer` pill. TalkBack reads it as a button named [description] instead of [text]. Its
 * touch target is 48 dp high and at least 48 dp wide, laid over the line rather than in it, so the line keeps its
 * height with and without the chip.
 */
data class LabelChip(
    val text: String,
    val description: String,
    val onClick: () -> Unit,
)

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
    LargeStepper(value, onValueChange, increment, label, modifier, note, blankText)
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
 * by its own label ("Fewest reps"), the buttons "Decrease Fewest reps" and "Increase Fewest reps".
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
    StepperFrame(label, modifier, note, spacing = Spacing.Xs) {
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
 * fields on one centred row below it. There is no plus and minus; the carry-over rules are those of [TimeEntry].
 */
@Composable
fun LargeTimeEntry(
    seconds: Long,
    onSecondsChange: (Long) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    showHours: Boolean = true,
) {
    StepperFrame(label, modifier) { TimeEntry(seconds, onSecondsChange, showHours = showHours) }
}

@Composable
private fun LargeStepper(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    increment: Double,
    label: String,
    modifier: Modifier,
    note: String?,
    blankText: String? = null,
    chip: LabelChip? = null,
) {
    val parts = rememberStepperParts(value, onValueChange, blankAllowed = blankText != null)
    StepperFrame(label, modifier, note, chip = chip) {
        StepButton(SetsmithIcons.Remove, stringResource(R.string.stepper_decrease, label)) { parts.stepBy(-increment) }
        LargeValueField(parts, label, Modifier.weight(1f, fill = false), VALUE_WIDTH, blankText)
        StepButton(SetsmithIcons.Add, stringResource(R.string.stepper_increase, label)) { parts.stepBy(increment) }
    }
}

/**
 * The label with its line (and the [note] or the [chip] at the end of the label's line), and under it [content] on a
 * centred row, its parts [spacing] apart.
 */
@Composable
private fun StepperFrame(
    label: String,
    modifier: Modifier,
    note: String? = null,
    spacing: Dp = Spacing.Lg,
    chip: LabelChip? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.Lg)
                    .padding(top = Spacing.Md, bottom = Spacing.Xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.alignByBaseline().semantics { heading() },
                )
                if (note != null) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f).alignByBaseline(),
                    )
                }
            }
            // Laid over the label's line at its end and measured to the line's height: it never makes the line taller.
            if (chip != null) {
                Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                    LabelChipView(chip)
                }
            }
        }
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
 * The pill of a [LabelChip]. Its tap target is 48 dp high whatever height the line gives it (`requiredHeightIn`), so
 * the target reaches over the line's padding while the line keeps its own height.
 */
@Composable
private fun LabelChipView(chip: LabelChip) {
    Box(
        modifier =
            Modifier
                .requiredHeightIn(min = Spacing.MinTouchTarget)
                .widthIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Button, onClick = chip.onClick)
                .clearAndSetSemantics {
                    contentDescription = chip.description
                    role = Role.Button
                    onClick {
                        chip.onClick()
                        true
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = chip.text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            modifier =
                Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = CHIP_PADDING_HORIZONTAL, vertical = CHIP_PADDING_VERTICAL),
        )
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

// The chip of the label line (EFF-05): its 16 sp line and 2 dp above and below stay within the label's 20 sp line.
private val CHIP_PADDING_HORIZONTAL = 10.dp
private val CHIP_PADDING_VERTICAL = 2.dp
private val VALUE_WIDTH = 132.dp

// The range's buttons and values (EFF-04): four 48 dp buttons, two 56 dp values and "to" fit 360 dp.
private val SMALL_BUTTON_WIDTH = 48.dp
private val RANGE_VALUE_WIDTH = 56.dp

@PreviewLightDark
@Composable
private fun LargeStepperPreview() {
    SetsmithTheme {
        Surface {
            Column {
                LargeNumberStepper(
                    value = 60.0,
                    onValueChange = {},
                    increment = 2.5,
                    label = "Weight (kg)",
                    chip = LabelChip("Try 62.5 kg", "Suggested weight 62.5 kg", {}),
                )
                OptionalLargeNumberStepper(
                    value = null,
                    onValueChange = {},
                    increment = 2.5,
                    label = "Weight (kg)",
                    blankText = "–",
                    note = "empty: from your last workout",
                )
                LargeRangeStepper(
                    from = RangeStepperValue(8, "Fewest reps", {}, {}),
                    to = RangeStepperValue(12, "Most reps", {}, {}),
                    label = "Reps",
                    toWord = "to",
                    blankText = "–",
                    note = "same number twice: no range",
                )
                LargeTimeEntry(seconds = 1500, onSecondsChange = {}, label = "Time")
            }
        }
    }
}
