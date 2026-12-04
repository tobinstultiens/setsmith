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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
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
 */
@Composable
fun LargeNumberStepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    increment: Double,
    label: String,
    modifier: Modifier = Modifier,
) {
    LargeStepper(value, { onValueChange(it ?: 0.0) }, increment, label, blankAllowed = false, modifier)
}

/**
 * A [LargeNumberStepper] that may be left empty (a blank field of a routine's predefined set): a null [value] shows an
 * empty field and emptying the field reports null. Plus and minus step an empty field from zero.
 */
@Composable
fun LargeOptionalNumberStepper(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    increment: Double,
    label: String,
    modifier: Modifier = Modifier,
) {
    LargeStepper(value, onValueChange, increment, label, blankAllowed = true, modifier)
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

/** A [LargeTimeEntry] that may be left empty; see [OptionalTimeEntry]. */
@Composable
fun LargeOptionalTimeEntry(
    seconds: Long?,
    onSecondsChange: (Long?) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    showHours: Boolean = true,
) {
    StepperFrame(label, modifier) { OptionalTimeEntry(seconds, onSecondsChange, showHours = showHours) }
}

@Composable
private fun LargeStepper(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    increment: Double,
    label: String,
    blankAllowed: Boolean,
    modifier: Modifier,
) {
    val parts = rememberStepperParts(value, onValueChange, blankAllowed)
    StepperFrame(label, modifier) {
        StepButton(SetsmithIcons.Remove, stringResource(R.string.stepper_decrease, label)) { parts.stepBy(-increment) }
        LargeValueField(parts, label, Modifier.weight(1f, fill = false))
        StepButton(SetsmithIcons.Add, stringResource(R.string.stepper_increase, label)) { parts.stepBy(increment) }
    }
}

/** The label with its line, and under it [content] on a centred row. */
@Composable
private fun StepperFrame(
    label: String,
    modifier: Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier =
                Modifier
                    .padding(horizontal = Spacing.Lg)
                    .padding(top = Spacing.Md, bottom = Spacing.Xs)
                    .semantics { heading() },
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = Spacing.Lg),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Lg, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) { content() }
    }
}

/** A minus or plus button: a rounded block, 64 dp wide and 48 dp high. */
@Composable
private fun StepButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(width = BUTTON_WIDTH, height = Spacing.MinTouchTarget)
                .clip(RoundedCornerShape(Spacing.BlockCorner))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun LargeValueField(
    parts: StepperParts,
    label: String,
    modifier: Modifier,
) {
    // 132 dp, wider with the font size; the row never gives it more than what the buttons leave.
    val width = VALUE_WIDTH * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Box(
        modifier = modifier.width(width).height(Spacing.MinTouchTarget),
        contentAlignment = Alignment.Center,
    ) {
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

@PreviewLightDark
@Composable
private fun LargeStepperPreview() {
    SetsmithTheme {
        Surface {
            Column {
                LargeNumberStepper(value = 67.5, onValueChange = {}, increment = 2.5, label = "Weight (kg)")
                LargeOptionalNumberStepper(value = null, onValueChange = {}, increment = 1.0, label = "Reps")
                LargeTimeEntry(seconds = 1500, onSecondsChange = {}, label = "Time")
            }
        }
    }
}
