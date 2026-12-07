package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.calc.SuggestionReason
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightSuggestion
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.EffortChoiceRow
import io.github.tobinstultiens.setsmith.core.ui.component.LabelChip
import io.github.tobinstultiens.setsmith.core.ui.component.LargeNumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.LargeTimeEntry
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryAction
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionRow
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionStyle
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.DistanceUnitChoice
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels

/**
 * The input area of the Track tab for one exercise type: per field a label above with a rule and the large centred
 * stepper below it (the time entry for a time), always in the order weight, reps, distance, time, then the effort row
 * (EFF-02, every type, while "Track effort" is on), then the primary action row directly under them: Save and Clear,
 * or Update and Delete while a set is selected, with Drop between them for an exercise that logs weight (EFF-03).
 *
 * In the drop state (EFF-03) the weight's label line ends in "50% of 60 kg", the reps' in "as many as you can", the
 * effort row gives way to the line "Drop of set 3: to failure" with the action "Not a drop" (also while "Track
 * effort" is off), and Save reads "Save drop".
 *
 * A set a routine planned (EFF-04, [TrainingUiState.target]) adds its targets in the room the labels already have: the
 * Reps label's line ends in "target 8–12" and the effort row's label has "target 8" under it, with that choice drawn
 * dashed. They add no height. With a suggested weight (EFF-05, [TrainingUiState.suggestion]) the Weight label's line
 * ends in the chip "Try 62.5 kg", which adds no height either.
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
    drops: TrainingDropActions = TrainingDropActions(),
) {
    val dropping = state.drop.active
    Column(modifier = Modifier.fillMaxWidth()) {
        if (type.hasWeight) WeightField(state, onWeightChange)
        if (type.hasReps) {
            LargeNumberStepper(
                value = state.reps.toDouble(),
                onValueChange = onRepsChange,
                increment = Stepping.REPS_INCREMENT,
                label = stringResource(R.string.training_reps_label),
                note =
                    if (dropping != null) {
                        stringResource(R.string.training_drop_reps_note)
                    } else {
                        state.target.range?.let { range ->
                            stringResource(
                                R.string.training_reps_target,
                                stringResource(R.string.rep_range_format, range.min, range.max),
                            )
                        }
                    },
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
        if (dropping != null) {
            DropStateRow(dropping, state.showEffort, drops.onNotADrop)
        } else if (state.showEffortRow) {
            EffortRow(state.effort, state.target.effort, onEffortSelect)
        }
        state.saveError?.let { error ->
            Text(
                text = stringResource(error.messageRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg),
            )
        }
        ActionButtons(state, onSaveClick, onClearClick, onUpdateClick, onDeleteClick, drops.onDropClick)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * The effort row of the Track tab (EFF-02): "Effort" and the choices 6 to 10, read as the group "Effort, 6 to 10";
 * with a routine's [target] (EFF-04) "target 8" under the label and that choice dashed, read "8, the target".
 */
@Composable
private fun EffortRow(
    effort: Effort?,
    target: Effort?,
    onEffortSelect: (Effort?) -> Unit,
) {
    EffortChoiceRow(
        label = stringResource(R.string.training_effort_label),
        selected = effort,
        onSelect = onEffortSelect,
        groupDescription = stringResource(R.string.training_effort_group),
        note = target?.let { stringResource(R.string.training_effort_target, it.value) },
        target = target,
    )
}

/**
 * The weight's stepper, labelled with the unit; in the drop state its label line ends in the drop's note, and with a
 * suggested weight (EFF-05) in the chip "Try 62.5 kg", whose tap puts that weight in the form.
 */
@Composable
private fun WeightField(
    state: TrainingUiState,
    onWeightChange: (Double) -> Unit,
) {
    val unit =
        stringResource(if (state.unitSystem == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds)
    LargeNumberStepper(
        value = state.weight,
        onValueChange = onWeightChange,
        increment = state.weightIncrement,
        label = stringResource(R.string.training_weight_label, unit),
        note = state.drop.active?.let { dropWeightNote(it, state.unitSystem) },
        chip = state.suggestion?.let { suggestionChip(it, state.unitSystem, onWeightChange) },
    )
}

/**
 * The chip of a suggested weight (EFF-05): "Try 62.5 kg", read "Suggested weight 62.5 kg, last time every set reached
 * 12 reps" (or "a set stayed below 8 reps"); a tap puts the weight in the form as if it was typed.
 */
@Composable
private fun suggestionChip(
    suggestion: WeightSuggestion,
    units: UnitSystem,
    onWeightChange: (Double) -> Unit,
): LabelChip {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val formatter = remember(units, locale, labels) { SetFormatter(units, locale, labels) }
    // The suggestion is in the exercise's unit; the formatter takes kilograms, which give that number back.
    val text = formatter.weight(UnitConverter.toStoredKilograms(suggestion.weight, units))
    val description =
        when (suggestion.reason) {
            SuggestionReason.TOP_REACHED -> R.plurals.training_suggest_up_description
            SuggestionReason.BELOW_BOTTOM -> R.plurals.training_suggest_down_description
        }
    return LabelChip(
        text = stringResource(R.string.training_suggest_chip, text),
        description = pluralStringResource(description, suggestion.reps, text, suggestion.reps),
        onClick = { onWeightChange(suggestion.weight) },
    )
}

/** "50% of 60 kg", or "from 60 kg" once the step's weight was changed: the weight's note in the drop state. */
@Composable
private fun dropWeightNote(
    drop: DropStateUi,
    units: UnitSystem,
): String {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val from = remember(units, locale, labels) { SetFormatter(units, locale, labels) }.weight(drop.setWeightKg)
    return drop.percent?.let { stringResource(R.string.training_drop_weight_note, it, from) }
        ?: stringResource(R.string.training_drop_weight_typed_note, from)
}

/**
 * The drop state's row in the place of the effort row (EFF-03, mock-up `Main.dc.html`): with [showEffort] (the
 * setting "Track effort") the label "Effort" stays with "Drop of set 3: to failure" under it in small grey type, as on
 * the board; without it nothing says "Effort" and the line takes the label's place. "Not a drop" is at the end, where
 * the choices were, and leaves the drop state.
 */
@Composable
private fun DropStateRow(
    drop: DropStateUi,
    showEffort: Boolean,
    onNotADrop: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget + Spacing.Xs * 2)
                .padding(start = Spacing.Lg, end = Spacing.Sm, top = Spacing.Xs, bottom = Spacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Column(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            val line = stringResource(R.string.training_drop_line, drop.setNumber)
            if (showEffort) {
                Text(
                    text = stringResource(R.string.training_effort_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(line, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        TextButton(onClick = onNotADrop, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
            Text(stringResource(R.string.training_not_a_drop))
        }
    }
}

/**
 * Save and Clear, or Update and Delete while a set is selected; for an exercise that logs weight Drop sits between
 * them (EFF-03), outlined, disabled while there is no set to drop from. In the drop state Save reads "Save drop". A
 * planned set selected by hand (EFF-06) has Save, which makes it done, and Delete.
 */
@Composable
private fun ActionButtons(
    state: TrainingUiState,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onDropClick: () -> Unit,
) {
    val drop =
        PrimaryAction(
            stringResource(R.string.training_drop),
            onDropClick,
            PrimaryActionStyle.Outlined,
            enabled = state.drop.canDrop,
        ).takeIf { state.drop.isAvailable }
    if (state.isPlannedSelected) {
        val save = PrimaryAction(stringResource(R.string.training_save), onSaveClick, enabled = state.canSave)
        val delete =
            PrimaryAction(stringResource(R.string.training_delete), onDeleteClick, PrimaryActionStyle.Destructive)
        if (drop == null) {
            PrimaryActionRow(first = save, second = delete)
        } else {
            PrimaryActionRow(first = save, second = drop, third = delete)
        }
    } else if (state.isEditing) {
        val update = PrimaryAction(stringResource(R.string.training_update), onUpdateClick, enabled = state.canSave)
        val delete =
            PrimaryAction(stringResource(R.string.training_delete), onDeleteClick, PrimaryActionStyle.Destructive)
        if (drop == null) {
            PrimaryActionRow(first = update, second = delete)
        } else {
            PrimaryActionRow(first = update, second = drop, third = delete)
        }
    } else {
        val saveLabel = if (state.drop.active != null) R.string.training_save_drop else R.string.training_save
        val save = PrimaryAction(stringResource(saveLabel), onSaveClick, enabled = state.canSave)
        val clear = PrimaryAction(stringResource(R.string.training_clear), onClearClick, PrimaryActionStyle.Tonal)
        if (drop == null) {
            PrimaryActionRow(first = save, second = clear)
        } else {
            PrimaryActionRow(first = save, second = drop, third = clear)
        }
    }
}

private fun SetError.messageRes(): Int =
    when (this) {
        SetError.EMPTY -> R.string.training_error_empty
        SetError.NEGATIVE -> R.string.training_error_negative
    }
