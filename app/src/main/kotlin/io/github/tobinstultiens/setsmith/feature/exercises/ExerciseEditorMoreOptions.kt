package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.ui.component.SegmentedChoice
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The new page's "More options": a 48 dp row with a caret, closed when the page opens, that says what it holds while
 * it is closed. Open it holds Notes, Link, the weight unit (only while Weight is logged) and the rest time. The
 * state is [ExerciseEditorUiState.moreOptionsOpen], which is kept through rotation and is open while a field inside
 * has an error.
 */
@Composable
internal fun MoreOptions(
    state: ExerciseEditorUiState,
    actions: ExerciseEditorActions,
) {
    val open = state.moreOptionsOpen
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val stateText =
            stringResource(if (open) R.string.exercise_more_options_open else R.string.exercise_more_options_closed)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { actions.extras.onMoreOptionsChange(!open) }
                    .heightIn(min = Spacing.MinTouchTarget)
                    .semantics { stateDescription = stateText },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.exercise_more_options),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (!open) {
                    Text(
                        text = stringResource(R.string.exercise_more_options_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = SetsmithIcons.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(if (open) CARET_OPEN_DEGREES else 0f),
            )
        }
        if (open) MoreOptionsFields(state, actions)
    }
}

private const val CARET_OPEN_DEGREES = 180f

@Composable
private fun MoreOptionsFields(
    state: ExerciseEditorUiState,
    actions: ExerciseEditorActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
        key(state.formGeneration) {
            NotesField(state.notes, actions.onNotesChange)
            LinkField(state.link, state.linkError, actions.extras.onLinkChange)
        }
        if (state.showsWeightUnit) WeightUnitSegments(state, actions.onWeightUnitChange)
        RestTimeRow(state, actions.extras.onRestChange)
    }
}

/** The weight unit of the exercise in one row of three: the app's unit (named), kg, lb. */
@Composable
private fun WeightUnitSegments(
    state: ExerciseEditorUiState,
    onSelect: (ExerciseWeightUnit) -> Unit,
) {
    val label = stringResource(R.string.exercise_weight_unit)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Md)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = Spacing.Xs))
        SegmentedChoice(
            options = ExerciseWeightUnit.entries,
            selected = state.weightUnit,
            onSelect = onSelect,
            label = { unit -> weightUnitSegmentLabel(unit, state) },
            groupDescription = label,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun weightUnitSegmentLabel(
    unit: ExerciseWeightUnit,
    state: ExerciseEditorUiState,
): String =
    when (unit) {
        ExerciseWeightUnit.APP_DEFAULT -> {
            stringResource(R.string.exercise_unit_app_short, stringResource(state.appUnitSystem.weightLabel()))
        }

        ExerciseWeightUnit.KILOGRAMS -> {
            stringResource(R.string.unit_kilograms)
        }

        ExerciseWeightUnit.POUNDS -> {
            stringResource(R.string.unit_pounds)
        }
    }
