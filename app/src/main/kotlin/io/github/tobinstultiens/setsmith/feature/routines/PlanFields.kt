package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.EffortChoiceRow
import io.github.tobinstultiens.setsmith.core.ui.component.LargeRangeStepper
import io.github.tobinstultiens.setsmith.core.ui.component.OptionalLargeNumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.OptionalTimeEntry
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryAction
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionRow
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionStyle
import io.github.tobinstultiens.setsmith.core.ui.component.RangeStepperValue
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.DistanceUnitChoice

/**
 * The plan form of a routine's set (EFF-04, mock-up `docs/design/effort-drop-sets/Plan.dc.html`), laid out like the
 * Track tab: per value of the exercise's type a label with its line and note and a large stepper under it (weight,
 * reps as a range of two values on one row, distance, time), then the effort target row (while "Track effort" is on),
 * the Drops row (a type with a weight), and the buttons: Add and Clear, or Update and Delete while a set is selected.
 * An empty field is a dash: it is filled in from the last workout when the routine is logged.
 */
@Composable
internal fun PlanFields(
    state: PredefinedSetsUiState,
    actions: PredefinedSetsActions,
) {
    val type = state.type
    val entry = state.entry
    val blank = stringResource(R.string.predefined_set_blank)
    Column(modifier = Modifier.fillMaxWidth()) {
        if (type.hasWeight) {
            val unit =
                stringResource(
                    if (state.weightUnits == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds,
                )
            OptionalLargeNumberStepper(
                value = entry.weight,
                onValueChange = actions.entry.onWeightChange,
                increment = state.weightIncrement,
                label = stringResource(R.string.training_weight_label, unit),
                blankText = blank,
                note = stringResource(R.string.plan_weight_note),
            )
        }
        if (type.hasReps) RangeField(state, actions.plan, blank)
        if (type.hasDistance) {
            OptionalLargeNumberStepper(
                value = entry.distance,
                onValueChange = actions.entry.onDistanceChange,
                increment = Stepping.distanceIncrement(entry.distanceUnit),
                label = stringResource(R.string.training_distance_label),
                blankText = blank,
                note = stringResource(R.string.plan_distance_note),
            )
            Box(modifier = Modifier.padding(horizontal = Spacing.Lg)) {
                DistanceUnitChoice(selected = entry.distanceUnit, onSelect = actions.entry.onDistanceUnitChange)
            }
        }
        if (type.hasTime) TimeField(state, actions)
        if (state.showEffort) {
            EffortChoiceRow(
                label = stringResource(R.string.training_effort_label),
                selected = state.effort,
                onSelect = actions.plan.onEffortSelect,
                groupDescription = stringResource(R.string.plan_effort_group),
                note =
                    stringResource(
                        if (state.effort != null) R.string.plan_effort_note_set else R.string.plan_effort_note_none,
                    ),
            )
        }
        if (type.hasWeight) DropsRow(state.dropOptions, state.drops.percents, actions.plan.onDropToggle)
        PlanButtons(state, actions)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The reps as a range: "from", "to" between, "to", each with its own minus and plus, on one row. */
@Composable
private fun RangeField(
    state: PredefinedSetsUiState,
    actions: PlanFormActions,
    blank: String,
) {
    LargeRangeStepper(
        from =
            RangeStepperValue(
                value = state.range.from,
                label = stringResource(R.string.plan_reps_from),
                onTyped = actions.onRepsFromTyped,
                onStep = actions.onRepsFromStep,
            ),
        to =
            RangeStepperValue(
                value = state.range.shownTo,
                label = stringResource(R.string.plan_reps_to),
                onTyped = actions.onRepsToTyped,
                onStep = actions.onRepsToStep,
            ),
        label = stringResource(R.string.training_reps_label),
        toWord = stringResource(R.string.plan_range_to),
        blankText = blank,
        note = stringResource(R.string.plan_reps_note),
    )
}

/**
 * A time: there is no large time entry that can be blank, so the time keeps the entry the form had (hours, minutes,
 * seconds, each may be emptied), under a label with its line like the other fields.
 */
@Composable
private fun TimeField(
    state: PredefinedSetsUiState,
    actions: PredefinedSetsActions,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.Md, bottom = Spacing.Xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = stringResource(R.string.training_time_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.plan_time_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.Xs), contentAlignment = Alignment.Center) {
            OptionalTimeEntry(seconds = state.entry.durationSeconds, onSecondsChange = actions.entry.onDurationChange)
        }
    }
}

/**
 * The Drops row: "Drops" with "after this set" or "none" under it, and a pill toggle per drop step ([options], largest
 * first; a planned percentage that is no longer a step stays until it is turned off). An "on" toggle is filled in the
 * accent colour. TalkBack reads the toggles as the group "Drops after this set", each "50%, on" or "off".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DropsRow(
    options: List<Int>,
    planned: List<Int>,
    onToggle: (Int) -> Unit,
) {
    val groupName = stringResource(R.string.plan_drops_group)
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // As in the effort row: the note wraps under the label rather than pushing the toggles to the next line.
        Column(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .padding(end = Spacing.Sm)
                    .semantics { hideFromAccessibility() },
        ) {
            Text(
                text = stringResource(R.string.plan_drops_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
            Text(
                text =
                    stringResource(
                        if (planned.isEmpty()) R.string.plan_drops_note_none else R.string.plan_drops_note_some,
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        Row(
            modifier = Modifier.selectableGroup().semantics { contentDescription = groupName },
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            for (percent in options) DropToggle(percent, percent in planned) { onToggle(percent) }
        }
    }
}

/** One drop toggle: "50%" in a 48 dp high pill, filled in the accent colour when on, else outlined. */
@Composable
private fun DropToggle(
    percent: Int,
    isOn: Boolean,
    onToggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .clip(CircleShape)
                .background(if (isOn) colors.primary else colors.surface)
                .border(1.dp, if (isOn) colors.primary else colors.outline, CircleShape)
                .toggleable(value = isOn, role = Role.Switch, onValueChange = { onToggle() })
                .padding(horizontal = Spacing.Lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.plan_drop_percent, percent),
            style = MaterialTheme.typography.titleSmall,
            color = if (isOn) colors.onPrimary else colors.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Add and Clear while adding; Update and Delete while a set is selected. */
@Composable
private fun PlanButtons(
    state: PredefinedSetsUiState,
    actions: PredefinedSetsActions,
) {
    if (state.selectedId != null) {
        PrimaryActionRow(
            first = PrimaryAction(stringResource(R.string.predefined_set_update), actions.onUpdate),
            second =
                PrimaryAction(
                    stringResource(R.string.predefined_set_delete),
                    actions.onDelete,
                    PrimaryActionStyle.Destructive,
                ),
        )
    } else {
        PrimaryActionRow(
            first = PrimaryAction(stringResource(R.string.predefined_set_add), actions.onAdd),
            second =
                PrimaryAction(stringResource(R.string.predefined_set_clear), actions.onClear, PrimaryActionStyle.Tonal),
        )
    }
}
