package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementGoalRules
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.component.FormDialog
import io.github.tobinstultiens.setsmith.core.ui.component.NumberField
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * Chooses the goal of a measurement (BDY-02): none, increase, decrease or a specific value typed in the measurement's
 * shown [unit]. It opens on [current]; a new specific value starts at [suggestedValue] (the latest entry), or empty
 * when there is none. What the domain rule refuses is not saved, and its error shows only once the user has typed in
 * the field or tried to save, not as soon as "Specific value" is picked. The draft survives rotation and the app being
 * killed.
 */
@Composable
internal fun MeasurementGoalDialog(
    measurementName: String,
    current: GoalSummary,
    suggestedValue: Double?,
    unit: ShownUnit,
    onSave: (kind: MeasurementGoalKind, value: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(current.kind) }
    var value by rememberSaveable { mutableStateOf(current.value ?: suggestedValue) }
    var showError by rememberSaveable { mutableStateOf(false) }
    val shown = value
    val valid =
        kind != MeasurementGoalKind.SPECIFIC_VALUE || (shown != null && MeasurementGoalRules.isValidShownValue(shown))
    FormDialog(
        title = stringResource(R.string.body_goal_dialog_title, measurementName),
        onDismiss = onDismiss,
        onSave = { if (valid) onSave(kind, shown ?: 0.0) else showError = true },
    ) {
        KindChoices(selected = kind, onSelect = { kind = it })
        if (kind == MeasurementGoalKind.SPECIFIC_VALUE) {
            NumberField(
                value = value,
                onValueChange = {
                    value = it
                    showError = true
                },
                label = stringResource(R.string.body_goal_value),
                unit = unitLabel(unit),
                isError = !valid && showError,
                supportingText = if (!valid && showError) stringResource(R.string.body_goal_value_error) else null,
            )
        }
    }
}

@Composable
private fun KindChoices(
    selected: MeasurementGoalKind,
    onSelect: (MeasurementGoalKind) -> Unit,
) {
    Column(modifier = Modifier.selectableGroup()) {
        for (choice in MeasurementGoalKind.entries) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.MinTouchTarget)
                        .selectable(selected = choice == selected, role = Role.RadioButton) { onSelect(choice) }
                        .padding(end = Spacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                RadioButton(selected = choice == selected, onClick = null)
                Text(text = goalKindLabel(choice), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun MeasurementGoalDialogPreview() {
    SetsmithTheme {
        Surface {
            MeasurementGoalDialog(
                measurementName = "Body Weight",
                current = GoalSummary(MeasurementGoalKind.SPECIFIC_VALUE, 75.0),
                suggestedValue = 81.5,
                unit = ShownUnit(MeasurementUnit.KILOGRAMS),
                onSave = { _, _ -> },
                onDismiss = {},
            )
        }
    }
}
