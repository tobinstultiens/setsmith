package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalError
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalMeasure
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.component.OptionalNumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.OptionalTimeEntry
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

internal const val GOAL_FORM_TAG = "goal-form"
internal const val GOAL_TARGET_ERROR_TAG = "goal-target-error"
internal const val GOAL_DATES_ERROR_TAG = "goal-dates-error"

private enum class FormDate { START, END }

/**
 * The add or change form of a goal: the exercise (tap to pick another), the goal type, the target in the exercise's
 * unit, and the optional start and end date. Each error is shown under its field.
 */
@Composable
internal fun GoalFormDialog(
    form: GoalFormState,
    actions: GoalFormActions,
) {
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        modifier = Modifier.testTag(GOAL_FORM_TAG),
        title = {
            Text(stringResource(if (form.isNew) R.string.goal_form_new_title else R.string.goal_form_change_title))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                ExerciseField(form, actions.onPickExercise)
                if (form.noGoalPossible) {
                    Text(
                        text = stringResource(R.string.goal_form_no_types, form.exerciseName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (form.types.isNotEmpty()) TypeField(form, actions.onTypeChange)
                if (form.type != null) TargetField(form, actions)
                DatesField(form, actions)
                if (form.refused) ErrorText(stringResource(R.string.goal_form_refused))
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onSave, enabled = form.canSave) {
                Text(stringResource(R.string.goal_form_save))
            }
        },
        dismissButton = { TextButton(onClick = actions.onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ExerciseField(
    form: GoalFormState,
    onPick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Button, onClick = onPick),
    ) {
        FieldLabel(stringResource(R.string.goal_form_exercise))
        Text(
            text = form.exerciseName.ifEmpty { stringResource(R.string.goal_form_choose_exercise) },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun TypeField(
    form: GoalFormState,
    onTypeChange: (GoalType) -> Unit,
) {
    FieldLabel(stringResource(R.string.goal_form_type))
    form.types.forEach { type ->
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .selectable(selected = type == form.type, role = Role.RadioButton) { onTypeChange(type) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            RadioButton(selected = type == form.type, onClick = null)
            Text(stringResource(type.label()), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun TargetField(
    form: GoalFormState,
    actions: GoalFormActions,
) {
    if (form.isTimeTarget) {
        FieldLabel(stringResource(R.string.goal_form_target_time))
        OptionalTimeEntry(seconds = form.targetSeconds, onSecondsChange = actions.onTargetSecondsChange)
    } else {
        val formatter = goalValueFormatter()
        val labels = unitLabels()
        val unit =
            when (form.measure) {
                GoalMeasure.WEIGHT -> formatter.weightLabel(form.weightUnit)
                GoalMeasure.DISTANCE -> formatter.distanceLabel(form.distanceUnit)
                else -> labels.reps
            }
        val label = stringResource(R.string.goal_form_target, unit)
        FieldLabel(label)
        OptionalNumberStepper(
            value = form.target,
            onValueChange = actions.onTargetChange,
            increment = if (form.measure == GoalMeasure.WEIGHT) form.weightIncrement else 1.0,
            label = label,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (form.targetError == GoalError.TARGET_NOT_ABOVE_ZERO) {
        ErrorText(stringResource(R.string.goal_form_error_target), Modifier.testTag(GOAL_TARGET_ERROR_TAG))
    }
}

@Composable
private fun DatesField(
    form: GoalFormState,
    actions: GoalFormActions,
) {
    var picking by rememberSaveable { mutableStateOf<FormDate?>(null) }
    val dates = goalDateFormat()
    FieldLabel(stringResource(R.string.goal_form_dates))
    DateRow(
        label = stringResource(R.string.goal_form_start),
        text = form.start?.let(dates::format) ?: stringResource(R.string.goal_form_no_start),
        clearDescription = stringResource(R.string.goal_form_clear_start).takeIf { form.start != null },
        onClick = { picking = FormDate.START },
        onClear = { actions.onStartChange(null) },
    )
    DateRow(
        label = stringResource(R.string.goal_form_end),
        text = form.end?.let(dates::format) ?: stringResource(R.string.goal_form_no_end),
        clearDescription = stringResource(R.string.goal_form_clear_end).takeIf { form.end != null },
        onClick = { picking = FormDate.END },
        onClear = { actions.onEndChange(null) },
    )
    if (form.datesError == GoalError.END_BEFORE_START) {
        ErrorText(stringResource(R.string.goal_form_error_dates), Modifier.testTag(GOAL_DATES_ERROR_TAG))
    }
    picking?.let { which ->
        GoalDatePicker(
            initial = if (which == FormDate.START) form.start else (form.end ?: form.start),
            onPicked = { if (which == FormDate.START) actions.onStartChange(it) else actions.onEndChange(it) },
            onDismiss = { picking = null },
        )
    }
}

/** A date with its label, tapped to pick one; with [clearDescription] it can be cleared to leave that end open. */
@Composable
private fun DateRow(
    label: String,
    text: String,
    clearDescription: String?,
    onClick: () -> Unit,
    onClear: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(role = Role.Button, onClick = onClick),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
        if (clearDescription != null) {
            TextButton(onClick = onClear, modifier = Modifier.semantics { contentDescription = clearDescription }) {
                Text(stringResource(R.string.goal_form_clear))
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = modifier,
    )
}

/** Material's date picker works in UTC milliseconds; this converts to and from a plain date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalDatePicker(
    initial: LocalDate?,
    onPicked: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onPicked(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    onDismiss()
                },
            ) { Text(stringResource(R.string.goal_form_date_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = state)
    }
}

@PreviewLightDark
@Composable
private fun GoalFormDialogPreview() {
    SetsmithTheme {
        GoalFormDialog(
            GoalFormState(
                isNew = true,
                exerciseId = 1,
                exerciseName = "Bench press",
                types = GoalType.forType(ExerciseType.WEIGHT_AND_REPS),
                type = GoalType.ESTIMATED_ONE_REP_MAX,
                target = 120.0,
                start = LocalDate.of(2026, 12, 1),
                end = LocalDate.of(2026, 11, 1),
                targetError = null,
                datesError = GoalError.END_BEFORE_START,
            ),
            GoalFormActions.None,
        )
    }
}
