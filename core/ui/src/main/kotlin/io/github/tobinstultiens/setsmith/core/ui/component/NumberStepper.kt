package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.util.Locale

/**
 * A number field with a minus button on its left and a plus button on its right.
 *
 * The user can type a value or step it by [increment]. The value never goes below zero and is shown
 * with the locale's decimal separator (see [NumberStepperLogic]). [label] names the field for TalkBack
 * ("Weight"); the buttons are announced as "Decrease Weight" and "Increase Weight". An empty field counts as zero.
 */
@Composable
fun NumberStepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    increment: Double,
    label: String,
    modifier: Modifier = Modifier,
) {
    Stepper(value, { onValueChange(it ?: 0.0) }, increment, label, blankAllowed = false, modifier)
}

/**
 * A [NumberStepper] that may be left empty, for a value that is optional (a blank field of a routine's predefined
 * set, RTN-02): a null [value] shows an empty field, and emptying the field reports null. Plus and minus step an
 * empty field from zero. Everything else is as in [NumberStepper].
 */
@Composable
fun OptionalNumberStepper(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    increment: Double,
    label: String,
    modifier: Modifier = Modifier,
) {
    Stepper(value, onValueChange, increment, label, blankAllowed = true, modifier)
}

/** The text state, input rules and stepping of a number stepper, shared by [NumberStepper] and `LargeNumberStepper`. */
internal class StepperParts(
    val state: TextFieldState,
    val sanitizer: InputTransformation,
    val stepBy: (Double) -> Unit,
)

/**
 * The state behind a number stepper: reports what the user typed or stepped to as a number (null for an empty field
 * with [blankAllowed], otherwise zero) and follows changes of [value] made from outside, keeping half-typed text
 * such as "2." or "" while the value matches.
 */
@Composable
internal fun rememberStepperParts(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    blankAllowed: Boolean,
): StepperParts {
    val locale = currentLocale()

    fun read(text: String): Double? = NumberStepperLogic.parse(text, locale) ?: if (blankAllowed) null else 0.0

    fun shown(number: Double?): String = number?.let { NumberStepperLogic.format(it, locale) }.orEmpty()

    val state = rememberTextFieldState(shown(value))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)
    val sanitizer =
        remember(locale) {
            InputTransformation {
                val clean = NumberStepperLogic.sanitize(asCharSequence().toString(), locale)
                if (clean != asCharSequence().toString()) replace(0, length, clean)
            }
        }

    // Follow changes made from outside, but keep half-typed text such as "2." or "" while the value matches.
    LaunchedEffect(value) {
        if (read(state.text.toString()) != value) state.setTextAndPlaceCursorAtEnd(shown(value))
    }
    // Report what the user typed (or stepped to) as a number.
    LaunchedEffect(state, locale) {
        snapshotFlow { read(state.text.toString()) }
            .collect { if (it != currentValue) currentOnValueChange(it) }
    }

    return StepperParts(state, sanitizer) { delta ->
        val current = NumberStepperLogic.parse(state.text.toString(), locale) ?: 0.0
        state.setTextAndPlaceCursorAtEnd(NumberStepperLogic.format(NumberStepperLogic.step(current, delta), locale))
    }
}

/** The stepper behind both: with [blankAllowed] an empty field is null, otherwise zero. */
@Composable
private fun Stepper(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    increment: Double,
    label: String,
    blankAllowed: Boolean,
    modifier: Modifier,
) {
    val parts = rememberStepperParts(value, onValueChange, blankAllowed)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        IconButton(onClick = { parts.stepBy(-increment) }) {
            Icon(SetsmithIcons.Remove, contentDescription = stringResource(R.string.stepper_decrease, label))
        }
        StepperField(state = parts.state, sanitizer = parts.sanitizer, label = label)
        IconButton(onClick = { parts.stepBy(increment) }) {
            Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.stepper_increase, label))
        }
    }
}

@Composable
private fun StepperField(
    state: TextFieldState,
    sanitizer: InputTransformation,
    label: String,
) {
    Box(
        modifier =
            Modifier
                .width(80.dp)
                .height(Spacing.MinTouchTarget)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            state = state,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            inputTransformation = sanitizer,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle =
                MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
internal fun currentLocale(): Locale = LocalLocale.current.platformLocale

@PreviewLightDark
@Composable
private fun OptionalNumberStepperPreview() {
    SetsmithTheme {
        Surface {
            OptionalNumberStepper(value = null, onValueChange = {}, increment = 2.5, label = "Weight")
        }
    }
}

@PreviewLightDark
@Composable
private fun NumberStepperPreview() {
    SetsmithTheme {
        Surface {
            NumberStepper(value = 82.5, onValueChange = {}, increment = 2.5, label = "Weight")
        }
    }
}
