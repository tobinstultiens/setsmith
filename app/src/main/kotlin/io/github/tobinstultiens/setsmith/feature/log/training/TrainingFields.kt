package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.component.TimeEntry
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate

/** The input fields and buttons of the Track tab, for the fields of one exercise type. */
@Composable
internal fun TypeFields(
    type: ExerciseType,
    state: TrainingUiState,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onDistanceChange: (Double) -> Unit,
    onDistanceUnitChange: (DistanceUnit) -> Unit,
    onDurationChange: (Long) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        // The fields are those of the exercise's type, always in the order weight, reps, distance, time.
        if (type.hasWeight) WeightField(state, onWeightChange)
        if (type.hasReps) {
            FieldRow(label = stringResource(R.string.training_reps_label)) {
                NumberStepper(
                    value = state.reps.toDouble(),
                    onValueChange = onRepsChange,
                    increment = Stepping.REPS_INCREMENT,
                    label = stringResource(R.string.training_reps),
                )
            }
        }
        if (type.hasDistance) {
            FieldRow(label = stringResource(R.string.training_distance_label)) {
                NumberStepper(
                    value = state.distance,
                    onValueChange = onDistanceChange,
                    increment = Stepping.distanceIncrement(state.distanceUnit),
                    label = stringResource(R.string.training_distance),
                )
            }
            DistanceUnitChoice(selected = state.distanceUnit, onSelect = onDistanceUnitChange)
        }
        if (type.hasTime) {
            FieldRow(label = stringResource(R.string.training_time_label)) {
                TimeEntry(seconds = state.durationSeconds, onSecondsChange = onDurationChange)
            }
        }
        state.saveError?.let { error ->
            Text(
                text = stringResource(error.messageRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ActionButtons(state, onSaveClick, onClearClick, onUpdateClick, onDeleteClick)
    }
}

@Composable
private fun WeightField(
    state: TrainingUiState,
    onWeightChange: (Double) -> Unit,
) {
    val unit =
        stringResource(
            if (state.unitSystem == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds,
        )
    FieldRow(label = stringResource(R.string.training_weight_label, unit)) {
        NumberStepper(
            value = state.weight,
            onValueChange = onWeightChange,
            increment = state.weightIncrement,
            label = stringResource(R.string.training_weight),
        )
    }
}

@Composable
private fun ActionButtons(
    state: TrainingUiState,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        if (state.isEditing) {
            Button(
                onClick = onUpdateClick,
                enabled = state.canSave,
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
            ) { Text(stringResource(R.string.training_update)) }
            OutlinedButton(
                onClick = onDeleteClick,
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.training_delete)) }
        } else {
            Button(
                onClick = onSaveClick,
                enabled = state.canSave,
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
            ) { Text(stringResource(R.string.training_save)) }
            OutlinedButton(
                onClick = onClearClick,
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
            ) { Text(stringResource(R.string.training_clear)) }
        }
    }
}

private fun SetError.messageRes(): Int =
    when (this) {
        SetError.EMPTY -> R.string.training_error_empty
        SetError.NEGATIVE -> R.string.training_error_negative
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
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.primary,
                    ),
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

@Composable
private fun FieldRow(
    label: String,
    field: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        field()
    }
}
