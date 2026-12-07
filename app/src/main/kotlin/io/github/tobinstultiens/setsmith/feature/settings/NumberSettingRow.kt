package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.NumberField
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepperLogic
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A number setting (the default weight increment, the default bar weight): the row shows the [title] and the current
 * [value] with its [unit]; a tap opens a small dialog with one number field (the unit after it; no label of its own, the title says what it is and is the field's name for screen readers), Cancel and OK. OK is
 * disabled while the typed number is not [isValid], and the field then shows [error] (given the [maximum] as text)
 * instead of the [hint]. Only OK reports the number, so the stored value is always one the domain accepts. No text
 * field is ever embedded in the list.
 */
@Composable
internal fun NumberSettingRow(
    title: String,
    value: Double,
    unit: String,
    hint: String,
    error: @Composable (maximum: String) -> String,
    maximum: Double,
    isValid: (Double?) -> Boolean,
    onChange: (Double?) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    var open by rememberSaveable { mutableStateOf(false) }
    val shown = NumberStepperLogic.format(value, locale) + " " + unit
    RowText(
        title = title,
        summary = shown,
        enabled = true,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { open = true }
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md)
                .semantics { stateDescription = shown },
    )
    RowDivider()
    if (open) {
        NumberSettingDialog(
            title = title,
            initial = value,
            unit = unit,
            hint = hint,
            error = error(NumberStepperLogic.format(maximum, locale)),
            isValid = isValid,
            onConfirm = {
                open = false
                onChange(it)
            },
            onDismiss = { open = false },
        )
    }
}

/** The dialog of a [NumberSettingRow]: one number field, Cancel and OK; the typed number survives rotation. */
@Composable
private fun NumberSettingDialog(
    title: String,
    initial: Double,
    unit: String,
    hint: String,
    error: String,
    isValid: (Double?) -> Boolean,
    onConfirm: (Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf<Double?>(initial) }
    val valid = isValid(typed)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            NumberField(
                value = typed,
                onValueChange = { typed = it },
                label = null,
                accessibilityLabel = title,
                unit = unit,
                isError = !valid,
                supportingText = if (valid) hint else error,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(typed) }, enabled = valid) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
