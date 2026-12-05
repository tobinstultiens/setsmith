package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateError
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateRules
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.FormDialog
import io.github.tobinstultiens.setsmith.core.ui.component.FormMenuItem
import io.github.tobinstultiens.setsmith.core.ui.component.NumberField
import io.github.tobinstultiens.setsmith.shared.ColorChoices

/**
 * Adds a plate or changes one (TLS-03): its weight in the unit of the list, how many are owned and its colour from the
 * palette. Saving shows the reason when `PlateRules` refuses the plate; an own plate can also be deleted here, from
 * the overflow menu, after a confirmation like every other delete.
 */
@Composable
internal fun PlateEditorDialog(
    editor: PlateEditorUi,
    unit: UnitSystem,
    actions: PlateEditorActions,
) {
    val title = if (editor.plateId == null) R.string.plates_editor_new else R.string.plates_editor_edit
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val weightText = rememberWeightText(unit)
    FormDialog(
        title = stringResource(title),
        onDismiss = actions.onDismiss,
        onSave = actions.onSave,
        menu =
            if (editor.canDelete) {
                listOf(
                    FormMenuItem(
                        stringResource(R.string.plates_editor_delete),
                        { confirmDelete = true },
                        destructive = true,
                    ),
                )
            } else {
                emptyList()
            },
    ) {
        PlateEditorFields(editor, unit, actions)
    }
    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.plates_delete_title),
            message = stringResource(R.string.plates_delete_message, weightText(editor.weight)),
            confirmLabel = stringResource(R.string.plates_editor_delete),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                confirmDelete = false
                actions.onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** The fields of the editor: weight, quantity, colour, and the reason a save was refused. */
@Composable
private fun PlateEditorFields(
    editor: PlateEditorUi,
    unit: UnitSystem,
    actions: PlateEditorActions,
) {
    NumberField(
        value = editor.weight,
        onValueChange = { actions.onWeightChange(it ?: 0.0) },
        label = stringResource(R.string.plates_editor_weight),
        unit = weightUnitLabel(unit),
        blankAllowed = false,
    )
    NumberField(
        value = editor.quantity.toDouble(),
        onValueChange = { actions.onQuantityChange(it ?: 0.0) },
        label = stringResource(R.string.plates_editor_quantity),
        blankAllowed = false,
        wholeNumber = true,
    )
    Text(stringResource(R.string.plates_editor_colour), style = MaterialTheme.typography.labelLarge)
    ColorChoices(colors = editor.colors, selected = editor.color, onSelect = actions.onColorChange)
    editor.error?.let { error ->
        Text(
            text = errorText(error, editor, unit),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun errorText(
    error: PlateError,
    editor: PlateEditorUi,
    unit: UnitSystem,
): String {
    val weightText = rememberWeightText(unit)
    return when (error) {
        PlateError.WEIGHT_NOT_ABOVE_ZERO -> {
            stringResource(R.string.plates_error_weight)
        }

        PlateError.WEIGHT_TOO_HIGH -> {
            stringResource(R.string.plates_error_weight_high, weightText(PlateRules.MAX_WEIGHT))
        }

        PlateError.DUPLICATE_WEIGHT -> {
            stringResource(R.string.plates_error_duplicate, weightText(editor.weight))
        }

        PlateError.QUANTITY_NEGATIVE, PlateError.QUANTITY_TOO_HIGH -> {
            stringResource(R.string.plates_error_quantity, PlateRules.MAX_QUANTITY)
        }

        PlateError.COLOR_NOT_ALLOWED -> {
            stringResource(R.string.plates_error_colour)
        }
    }
}
