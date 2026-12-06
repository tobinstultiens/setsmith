package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseIncrement
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.IncrementError
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTime
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimeError
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.ui.component.NumberField
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepperLogic
import io.github.tobinstultiens.setsmith.core.ui.component.TimeEntry
import io.github.tobinstultiens.setsmith.core.ui.format.SetValueFormat
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.unitLabels

/**
 * The edit page's "Defaults": one row per setting in the style of the Settings list, each showing its current value
 * (or "App default" with the app's value) and opening a small dialog or menu. The weight unit and the weight step
 * are only there while Weight is logged. A value a dialog does not accept is never stored, so a row never shows an
 * invalid value.
 */
@Composable
internal fun DefaultsSection(
    state: ExerciseEditorUiState,
    actions: ExerciseEditorActions,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.exercise_defaults), Modifier.padding(bottom = Spacing.Xs))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (state.showsWeightUnit) {
            WeightUnitRow(state, actions.onWeightUnitChange)
            WeightStepRow(state, actions.extras.onIncrementChange)
        }
        RestTimeRow(state, actions.extras.onRestChange)
        if (state.graphOptions.isNotEmpty()) GraphRow(state, actions.extras.onDefaultGraphChange)
    }
}

/** A row of the list: the [title] at the start, the current [value] and a chevron at the end, 48 dp or more. */
@Composable
internal fun ValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = Spacing.MinTouchTarget)
                .semantics { stateDescription = value },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(SetsmithIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun WeightUnitRow(
    state: ExerciseEditorUiState,
    onSelect: (ExerciseWeightUnit) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val appUnit = stringResource(state.appUnitSystem.weightLabel())
    val labels =
        ExerciseWeightUnit.entries.associateWith { unit ->
            when (unit) {
                ExerciseWeightUnit.APP_DEFAULT -> stringResource(R.string.exercise_app_default_value, appUnit)
                ExerciseWeightUnit.KILOGRAMS -> stringResource(R.string.unit_kilograms)
                ExerciseWeightUnit.POUNDS -> stringResource(R.string.unit_pounds)
            }
        }
    ValueRow(stringResource(R.string.exercise_weight_unit), labels.getValue(state.weightUnit), { open = true })
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.exercise_weight_unit_dialog_title)) },
            text = {
                Column(modifier = Modifier.selectableGroup()) {
                    for ((unit, text) in labels) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Spacing.MinTouchTarget)
                                    .selectable(selected = unit == state.weightUnit, role = Role.RadioButton) {
                                        open = false
                                        onSelect(unit)
                                    },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = unit == state.weightUnit, onClick = null)
                            Text(text, modifier = Modifier.padding(start = Spacing.Md))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun WeightStepRow(
    state: ExerciseEditorUiState,
    onChange: (Double?) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val locale = currentLocale()
    val unit = stringResource(state.incrementUnit.weightLabel())
    val appStep = NumberStepperLogic.format(state.appIncrement, locale) + " " + unit
    val own = state.weightIncrement
    val value =
        if (own == null) {
            stringResource(R.string.exercise_app_default_value, appStep)
        } else {
            NumberStepperLogic.format(own, locale) + " " + unit
        }
    ValueRow(stringResource(R.string.exercise_increment), value, { open = true })
    if (open) {
        // The dialog starts over with the stored step each time it opens; only OK reports a number.
        var typed by rememberSaveable { mutableStateOf(own) }
        val error = ExerciseIncrement.error(typed)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.exercise_step_dialog_title)) },
            text = {
                NumberField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = stringResource(R.string.exercise_increment),
                    unit = unit,
                    isError = error != null,
                    supportingText =
                        when (error) {
                            IncrementError.NOT_ABOVE_ZERO -> stringResource(R.string.exercise_increment_not_above_zero)
                            null -> stringResource(R.string.exercise_step_dialog_hint, appStep)
                        },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        open = false
                        onChange(typed)
                    },
                    enabled = error == null,
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/**
 * The default rest time as a row with its value ("App default (2:00)" or "1:30") that opens a dialog with the shared
 * minutes-and-seconds entry; 0:00 means the app's default. Used by the new page's "More options" and the edit page's
 * Defaults, so both open the same dialog.
 */
@Composable
internal fun RestTimeRow(
    state: ExerciseEditorUiState,
    onChange: (Long) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val format = SetValueFormat(state.appUnitSystem, currentLocale(), unitLabels())
    val value =
        if (state.restSeconds == 0L) {
            stringResource(R.string.exercise_app_default_value, format.time(state.appRestSeconds))
        } else {
            format.time(state.restSeconds)
        }
    ValueRow(stringResource(R.string.exercise_rest), value, { open = true }, isError = state.restError != null)
    if (open) {
        var typed by rememberSaveable { mutableStateOf(state.restSeconds) }
        val error = RestTime.error(typed)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.exercise_rest_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    TimeEntry(seconds = typed, onSecondsChange = { typed = it }, showHours = false)
                    Text(
                        text =
                            when (error) {
                                RestTimeError.TOO_LONG -> {
                                    stringResource(
                                        R.string.exercise_rest_too_long,
                                        (RestTime.MAX_SECONDS / SECONDS_PER_MINUTE).toInt(),
                                    )
                                }

                                null -> {
                                    stringResource(R.string.exercise_rest_default)
                                }
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color =
                            if (error !=
                                null
                            ) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        open = false
                        onChange(typed)
                    },
                    enabled = error == null,
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

private const val SECONDS_PER_MINUTE = 60

/** "Graph opens on": the metrics of the form's type; the row opens a menu with the chosen one marked. */
@Composable
private fun GraphRow(
    state: ExerciseEditorUiState,
    onSelect: (GraphMetric?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val none = stringResource(R.string.exercise_default_graph_none)
    val options =
        listOf<Pair<GraphMetric?, String>>(null to none) + state.graphOptions.map { it to stringResource(it.label()) }
    val current = options.firstOrNull { it.first == state.defaultGraph }?.second ?: none
    Box {
        ValueRow(stringResource(R.string.exercise_default_graph), current, { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for ((metric, text) in options) {
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(metric)
                    },
                    modifier = Modifier.semantics { selected = metric == state.defaultGraph },
                )
            }
        }
    }
}
