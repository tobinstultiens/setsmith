package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementRules
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * Asks for the name and unit of a new measurement. The unit is one of kg, lb, cm, in, % or a unit
 * the user names; "Add" is enabled once the domain rule accepts the input.
 */
@Composable
internal fun AddMeasurementDialog(
    onAdd: (name: String, unit: MeasurementUnit, customUnit: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf(MeasurementUnit.KILOGRAMS) }
    var customUnit by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.body_add_measurement)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.body_measurement_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                UnitChoices(selected = unit, onSelect = { unit = it })
                if (unit == MeasurementUnit.CUSTOM) {
                    TextField(
                        value = customUnit,
                        onValueChange = { customUnit = it },
                        label = { Text(stringResource(R.string.body_custom_unit_text)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(name, unit, customUnit) },
                enabled = MeasurementRules.isValidNewMeasurement(name, unit, customUnit),
            ) { Text(stringResource(R.string.body_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.body_cancel)) } },
    )
}

@Composable
private fun UnitChoices(
    selected: MeasurementUnit,
    onSelect: (MeasurementUnit) -> Unit,
) {
    Column(modifier = Modifier.selectableGroup()) {
        Text(stringResource(R.string.body_unit), style = MaterialTheme.typography.labelLarge)
        for (choice in MeasurementUnit.customChoices) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.MinTouchTarget)
                        .selectable(selected = choice == selected, role = Role.RadioButton) { onSelect(choice) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                RadioButton(selected = choice == selected, onClick = null)
                Text(
                    text =
                        if (choice == MeasurementUnit.CUSTOM) {
                            stringResource(R.string.body_custom_unit)
                        } else {
                            unitLabel(ShownUnit(choice))
                        },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun AddMeasurementDialogPreview() {
    SetsmithTheme {
        Surface {
            AddMeasurementDialog(onAdd = { _, _, _ -> }, onDismiss = {})
        }
    }
}
