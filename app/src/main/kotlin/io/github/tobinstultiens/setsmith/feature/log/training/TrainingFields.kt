package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.EffortChoiceRow
import io.github.tobinstultiens.setsmith.core.ui.component.LargeNumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.LargeTimeEntry
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryAction
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionRow
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionStyle
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.DistanceUnitChoice

/**
 * The input area of the Track tab for one exercise type: per field a label above with a rule and the large centred
 * stepper below it (the time entry for a time), always in the order weight, reps, distance, time, then the effort row
 * (EFF-02, every type, while "Track effort" is on), then the primary action row directly under them: Save and Clear,
 * or Update and Delete while a set is selected.
 */
@Composable
internal fun TypeFields(
    type: ExerciseType,
    state: TrainingUiState,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onDistanceChange: (Double) -> Unit,
    onDistanceUnitChange: (DistanceUnit) -> Unit,
    onDurationChange: (Long) -> Unit,
    onEffortSelect: (Effort?) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (type.hasWeight) {
            val unit =
                stringResource(
                    if (state.unitSystem == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds,
                )
            LargeNumberStepper(
                value = state.weight,
                onValueChange = onWeightChange,
                increment = state.weightIncrement,
                label = stringResource(R.string.training_weight_label, unit),
            )
        }
        if (type.hasReps) {
            LargeNumberStepper(
                value = state.reps.toDouble(),
                onValueChange = onRepsChange,
                increment = Stepping.REPS_INCREMENT,
                label = stringResource(R.string.training_reps_label),
            )
        }
        if (type.hasDistance) {
            LargeNumberStepper(
                value = state.distance,
                onValueChange = onDistanceChange,
                increment = Stepping.distanceIncrement(state.distanceUnit),
                label = stringResource(R.string.training_distance_label),
            )
            Box(modifier = Modifier.padding(horizontal = Spacing.Lg)) {
                DistanceUnitChoice(selected = state.distanceUnit, onSelect = onDistanceUnitChange)
            }
        }
        if (type.hasTime) {
            LargeTimeEntry(
                seconds = state.durationSeconds,
                onSecondsChange = onDurationChange,
                label = stringResource(R.string.training_time_label),
            )
        }
        if (state.showEffort) EffortRow(state.effort, onEffortSelect)
        state.saveError?.let { error ->
            Text(
                text = stringResource(error.messageRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg),
            )
        }
        ActionButtons(state, onSaveClick, onClearClick, onUpdateClick, onDeleteClick)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The effort row of the Track tab (EFF-02): "Effort" and the choices 6 to 10, read as the group "Effort, 6 to 10". */
@Composable
private fun EffortRow(
    effort: Effort?,
    onEffortSelect: (Effort?) -> Unit,
) {
    EffortChoiceRow(
        label = stringResource(R.string.training_effort_label),
        selected = effort,
        onSelect = onEffortSelect,
        groupDescription = stringResource(R.string.training_effort_group),
    )
}

@Composable
private fun ActionButtons(
    state: TrainingUiState,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    if (state.isEditing) {
        PrimaryActionRow(
            first = PrimaryAction(stringResource(R.string.training_update), onUpdateClick, enabled = state.canSave),
            second =
                PrimaryAction(stringResource(R.string.training_delete), onDeleteClick, PrimaryActionStyle.Destructive),
        )
    } else {
        PrimaryActionRow(
            first = PrimaryAction(stringResource(R.string.training_save), onSaveClick, enabled = state.canSave),
            second = PrimaryAction(stringResource(R.string.training_clear), onClearClick, PrimaryActionStyle.Tonal),
        )
    }
}

private fun SetError.messageRes(): Int =
    when (this) {
        SetError.EMPTY -> R.string.training_error_empty
        SetError.NEGATIVE -> R.string.training_error_negative
    }
