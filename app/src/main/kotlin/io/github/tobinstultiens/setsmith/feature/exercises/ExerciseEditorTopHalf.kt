package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseMeasures
import io.github.tobinstultiens.setsmith.core.domain.calc.SetField
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels

/** A section's name in the accent colour, the same on both pages. */
@Composable
internal fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}

private val ChipShape = RoundedCornerShape(Spacing.MinTouchTarget / 2)

/**
 * The category as a wrapping row of chips in the user's order, each with its colour dot and name; the chosen one has
 * the accent container fill, a thicker accent outline and a heavier name, and is read as selected. The last chip,
 * "New", opens the new-category dialog. Without categories only that chip is shown, under the "add a category first"
 * text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryChips(
    state: ExerciseEditorUiState,
    onSelect: (Long) -> Unit,
    onNew: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        SectionLabel(stringResource(R.string.exercise_category))
        if (state.categories.isEmpty()) {
            Text(
                text = stringResource(R.string.exercise_no_categories),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            for (category in state.categories) {
                CategoryChip(category, selected = category.id == state.categoryId) { onSelect(category.id) }
            }
            NewCategoryChip(onNew)
        }
    }
}

@Composable
private fun CategoryChip(
    category: EditorCategoryUi,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .chipLook(selected)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        CategoryMarker(color = Color(category.color))
        Text(
            text = category.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The last chip: outlined, with a plus, and it starts the new-category flow instead of choosing a category. */
@Composable
private fun NewCategoryChip(onClick: () -> Unit) {
    val description = stringResource(R.string.exercise_new_category)
    Row(
        modifier =
            Modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .border(BorderStroke(1.dp, MaterialTheme.colorScheme.primary), ChipShape)
                .clip(ChipShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(horizontal = Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        Icon(SetsmithIcons.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            text = stringResource(R.string.exercise_category_new_chip),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** The chip and toggle look: a quiet outline, or (chosen) the accent container with a thicker accent outline. */
@Composable
internal fun Modifier.chipLook(selected: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    val outline = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outline)
    return this
        .clip(ChipShape)
        .background(if (selected) colors.primaryContainer else Color.Transparent)
        .border(outline, ChipShape)
}

/**
 * "What you log": four equal toggles (Weight, Reps, Distance, Time) with the hint "Pick one or two". On a new
 * exercise a sample set under them shows what will be logged, in the weight unit the form would use; on an existing
 * one a line says how many sets are logged and as what, when there are any. The rule that a third toggle replaces
 * the one chosen earlier, and the type each choice means, are domain's ([ExerciseMeasures]).
 */
@Composable
internal fun WhatYouLog(
    state: ExerciseEditorUiState,
    onToggle: (SetField) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            SectionLabel(stringResource(R.string.exercise_what_you_log))
            Text(
                text = stringResource(R.string.exercise_pick_one_or_two),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MeasureToggles(state.measures, onToggle)
        if (state.isNew) {
            SampleSet(state)
        } else if (state.loggedSets > 0) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.exercise_logged_as,
                        state.loggedSets,
                        state.loggedSets,
                        stringResource(state.storedType.label()),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Four toggles in one row; at a large font size two rows of two, so no name is cut or broken. */
@Composable
private fun MeasureToggles(
    chosen: List<SetField>,
    onToggle: (SetField) -> Unit,
) {
    val perRow = if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) 2 else SetField.entries.size
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        for (row in SetField.entries.chunked(perRow)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                for (field in row) {
                    MeasureToggle(field, field in chosen, Modifier.weight(1f)) { onToggle(field) }
                }
            }
        }
    }
}

private const val LARGE_FONT_SCALE = 1.15f

@Composable
private fun MeasureToggle(
    field: SetField,
    on: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val state = stringResource(if (on) R.string.exercise_measure_on else R.string.exercise_measure_off)
    Box(
        modifier =
            modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .chipLook(on)
                .toggleable(value = on, role = Role.Checkbox, onValueChange = { onClick() })
                .semantics { stateDescription = state }
                .padding(horizontal = Spacing.Xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(field.toggleLabel()),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
            color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** "A set will look like 60 kg × 8": the fixed example of [ExerciseMeasures.sampleSet] in the app's set format. */
@Composable
private fun SampleSet(state: ExerciseEditorUiState) {
    val locale = currentLocale()
    val labels = unitLabels()
    val text =
        SetFormatter(state.incrementUnit, locale, labels)
            .format(ExerciseMeasures.sampleSet(state.incrementUnit), state.type)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Spacing.Md))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Text(
            text = stringResource(R.string.exercise_sample_label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}
