package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryMatch
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The filter dialog. Every change applies at once (there is no draft): "Done" only closes it and "Clear filter"
 * removes everything. The weight and reps fields are offered only when the chosen exercise records them.
 */
@Composable
internal fun FilterDialog(
    filter: CalendarFilterUi,
    actions: CalendarActions,
) {
    AlertDialog(
        onDismissRequest = actions.onFilterDismiss,
        title = { Text(stringResource(R.string.calendar_filter_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                CategorySection(filter, actions)
                ExerciseSection(filter, actions)
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onFilterDismiss) { Text(stringResource(R.string.calendar_filter_done)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onFilterClear, enabled = filter.isActive) {
                Text(stringResource(R.string.calendar_filter_clear))
            }
        },
    )
}

@Composable
private fun CategorySection(
    filter: CalendarFilterUi,
    actions: CalendarActions,
) {
    SectionHeader(title = stringResource(R.string.calendar_filter_categories))
    for (category in filter.categories) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .toggleable(
                        value = category.isSelected,
                        role = Role.Checkbox,
                        onValueChange = { actions.onFilterCategoryToggle(category.id) },
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Checkbox(checked = category.isSelected, onCheckedChange = null)
            CategoryMarker(color = Color(category.color))
            Text(text = category.name, style = MaterialTheme.typography.bodyLarge)
        }
    }
    for (match in CategoryMatch.entries) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .selectable(
                        selected = filter.categoryMatch == match,
                        role = Role.RadioButton,
                        onClick = { actions.onFilterMatchChange(match) },
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            RadioButton(selected = filter.categoryMatch == match, onClick = null)
            Text(
                text =
                    stringResource(
                        if (match ==
                            CategoryMatch.ALL
                        ) {
                            R.string.calendar_filter_match_all
                        } else {
                            R.string.calendar_filter_match_any
                        },
                    ),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun ExerciseSection(
    filter: CalendarFilterUi,
    actions: CalendarActions,
) {
    SectionHeader(title = stringResource(R.string.calendar_filter_exercise))
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        Text(
            text = filter.selectedExercise?.name ?: stringResource(R.string.calendar_filter_any_exercise),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(role = Role.DropdownList) { expanded = true }
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.calendar_filter_any_exercise)) },
                onClick = {
                    expanded = false
                    actions.onFilterExerciseChange(null)
                },
            )
            for (exercise in filter.exercises) {
                DropdownMenuItem(
                    text = { Text(exercise.name) },
                    onClick = {
                        expanded = false
                        actions.onFilterExerciseChange(exercise.id)
                    },
                )
            }
        }
    }
    if (filter.showWeight) {
        OutlinedTextField(
            value = filter.weightText,
            onValueChange = actions.onFilterWeightChange,
            label = { Text(stringResource(R.string.calendar_filter_weight, weightUnitLabel(filter.weightUnit))) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.Xs),
        )
    }
    if (filter.showReps) {
        OutlinedTextField(
            value = filter.repsText,
            onValueChange = actions.onFilterRepsChange,
            label = { Text(stringResource(R.string.calendar_filter_reps)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.Xs),
        )
    }
}
