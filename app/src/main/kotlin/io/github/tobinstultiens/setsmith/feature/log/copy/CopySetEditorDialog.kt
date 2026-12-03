package io.github.tobinstultiens.setsmith.feature.log.copy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.TimeEntry
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.unitLabels

/** What the editor of a copied set does; every action goes to the ViewModel. */
data class CopySetEditorActions(
    val onWeightChange: (Double) -> Unit = {},
    val onRepsChange: (Double) -> Unit = {},
    val onDistanceChange: (Double) -> Unit = {},
    val onDistanceUnitChange: (DistanceUnit) -> Unit = {},
    val onDurationChange: (Long) -> Unit = {},
    val onDone: () -> Unit = {},
    val onReset: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/**
 * Changes the values of one set for the copy only, with the fields of the Track tab for the exercise's type (weight,
 * reps, distance with its unit, time, in that order) and its check for a set without any value. The logged set is
 * never written; "As logged" gives the copy the logged values again.
 */
@Composable
internal fun CopySetEditorDialog(
    editor: CopySetEditorUi,
    actions: CopySetEditorActions,
) {
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        title = { Text(stringResource(R.string.copy_edit_title, editor.number, editor.exerciseName)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                Text(
                    text = stringResource(R.string.copy_edit_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                EditorFields(editor, actions)
                editor.error?.let { error ->
                    Text(
                        text =
                            stringResource(
                                when (error) {
                                    SetError.EMPTY -> R.string.training_error_empty
                                    SetError.NEGATIVE -> R.string.training_error_negative
                                },
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onDone, enabled = editor.canSave) {
                Text(stringResource(R.string.copy_edit_done))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onReset) { Text(stringResource(R.string.copy_edit_reset)) }
        },
    )
}

@Composable
private fun EditorFields(
    editor: CopySetEditorUi,
    actions: CopySetEditorActions,
) {
    val type = editor.type
    if (type.hasWeight) {
        val unit =
            stringResource(
                if (editor.weightUnits == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds,
            )
        Field(stringResource(R.string.training_weight_label, unit)) {
            NumberStepper(
                value = editor.weight,
                onValueChange = actions.onWeightChange,
                increment = editor.weightIncrement,
                label = stringResource(R.string.training_weight),
            )
        }
    }
    if (type.hasReps) {
        Field(stringResource(R.string.training_reps_label)) {
            NumberStepper(
                value = editor.reps.toDouble(),
                onValueChange = actions.onRepsChange,
                increment = Stepping.REPS_INCREMENT,
                label = stringResource(R.string.training_reps),
            )
        }
    }
    if (type.hasDistance) {
        Field(stringResource(R.string.training_distance_label)) {
            NumberStepper(
                value = editor.distance,
                onValueChange = actions.onDistanceChange,
                increment = Stepping.distanceIncrement(editor.distanceUnit),
                label = stringResource(R.string.training_distance),
            )
        }
        DistanceUnitChoice(editor.distanceUnit, actions.onDistanceUnitChange)
    }
    if (type.hasTime) {
        Field(stringResource(R.string.training_time_label)) {
            TimeEntry(seconds = editor.durationSeconds, onSecondsChange = actions.onDurationChange)
        }
    }
}

@Composable
private fun Field(
    label: String,
    field: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        field()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DistanceUnitChoice(
    selected: DistanceUnit,
    onSelect: (DistanceUnit) -> Unit,
) {
    val labels = unitLabels()
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        DistanceUnit.entries.forEachIndexed { index, unit ->
            SegmentedButton(
                selected = unit == selected,
                onClick = { onSelect(unit) },
                shape = SegmentedButtonDefaults.itemShape(index, DistanceUnit.entries.size),
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
            ) {
                Text(
                    when (unit) {
                        DistanceUnit.METRES -> labels.metres
                        DistanceUnit.KILOMETRES -> labels.kilometres
                        DistanceUnit.MILES -> labels.miles
                        DistanceUnit.FEET -> labels.feet
                    },
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun CopySetEditorDialogPreview() {
    SetsmithTheme {
        CopySetEditorDialog(
            CopySetEditorUi(
                setId = 1,
                number = 2,
                exerciseName = "Bench Press",
                type = ExerciseType.WEIGHT_AND_REPS,
                weightUnits = UnitSystem.METRIC,
                weightIncrement = 2.5,
                weight = 97.5,
                reps = 5,
                distance = 0.0,
                distanceUnit = DistanceUnit.METRES,
                durationSeconds = 0,
                error = null,
            ),
            CopySetEditorActions(),
        )
    }
}
