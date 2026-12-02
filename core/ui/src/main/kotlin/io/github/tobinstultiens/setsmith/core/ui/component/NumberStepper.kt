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
 * ("Weight"); the buttons are announced as "Decrease Weight" and "Increase Weight".
 */
@Composable
fun NumberStepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    increment: Double,
    label: String,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    val state = rememberTextFieldState(NumberStepperLogic.format(value, locale))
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
        if ((NumberStepperLogic.parse(state.text.toString(), locale) ?: 0.0) != value) {
            state.setTextAndPlaceCursorAtEnd(NumberStepperLogic.format(value, locale))
        }
    }
    // Report what the user typed (or stepped to) as a number.
    LaunchedEffect(state, locale) {
        snapshotFlow { NumberStepperLogic.parse(state.text.toString(), locale) ?: 0.0 }
            .collect { if (it != currentValue) currentOnValueChange(it) }
    }

    fun stepBy(delta: Double) {
        val current = NumberStepperLogic.parse(state.text.toString(), locale) ?: 0.0
        state.setTextAndPlaceCursorAtEnd(NumberStepperLogic.format(NumberStepperLogic.step(current, delta), locale))
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        IconButton(onClick = { stepBy(-increment) }) {
            Icon(SetsmithIcons.Remove, contentDescription = stringResource(R.string.stepper_decrease, label))
        }
        StepperField(state = state, sanitizer = sanitizer, label = label)
        IconButton(onClick = { stepBy(increment) }) {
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
private fun currentLocale(): Locale = LocalLocale.current.platformLocale

@PreviewLightDark
@Composable
private fun NumberStepperPreview() {
    SetsmithTheme {
        Surface {
            NumberStepper(value = 82.5, onValueChange = {}, increment = 2.5, label = "Weight")
        }
    }
}
