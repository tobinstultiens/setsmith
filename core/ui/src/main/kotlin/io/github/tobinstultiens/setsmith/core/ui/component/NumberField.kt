package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A number typed into a form, the same in every editor outside the Track tab: [label] above, then the number,
 * left-aligned on a line, with the [unit] after it as a suffix. It takes the input rules of [NumberStepperLogic] (up
 * to two decimals, the locale's separator, "." or "," accepted) and is at least 48 dp high. A value that is nudged up
 * and down uses [LargeNumberStepper] instead. A field in a dialog whose title already says what it is passes a null
 * [label] (nothing is drawn) and the title as [accessibilityLabel], which is what a screen reader announces for the field. With [blankAllowed] an empty field is null, otherwise zero. With [wholeNumber] (a quantity) only digits are accepted,
 * no decimal separator, so nothing typed is rewritten.
 */
@Composable
fun NumberField(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    label: String?,
    modifier: Modifier = Modifier,
    unit: String? = null,
    accessibilityLabel: String? = label,
    blankAllowed: Boolean = true,
    wholeNumber: Boolean = false,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    val parts = rememberStepperParts(value, onValueChange, blankAllowed)
    Column(modifier = modifier.fillMaxWidth()) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.MinTouchTarget),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                state = parts.state,
                modifier =
                    Modifier.weight(1f).semantics {
                        accessibilityLabel?.let { contentDescription = it }
                    },
                inputTransformation = if (wholeNumber) DigitsOnly else parts.sanitizer,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle =
                    MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Start,
                    ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = if (wholeNumber) KeyboardType.Number else KeyboardType.Decimal,
                    ),
            )
            if (unit != null) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Spacing.Sm),
                )
            }
        }
        HorizontalDivider(
            thickness = if (isError) 2.dp else 1.dp,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
        )
        supportingText?.let { SupportingText(it, isError) }
    }
}

private val DigitsOnly =
    InputTransformation {
        val digits = asCharSequence().filter { it.isDigit() }.toString()
        if (digits != asCharSequence().toString()) replace(0, length, digits)
    }

@Composable
private fun SupportingText(
    text: String,
    isError: Boolean,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.Xs),
    )
}

@PreviewLightDark
@Composable
private fun NumberFieldPreview() {
    SetsmithTheme {
        Surface {
            Column(modifier = Modifier.padding(Spacing.Lg)) {
                NumberField(value = 81.5, onValueChange = {}, label = "Value", unit = "kg")
            }
        }
    }
}
