package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.DragHandle
import io.github.tobinstultiens.setsmith.core.ui.component.OptionalNumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.OptionalTimeEntry
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.DistanceUnitChoice
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels

/** The test tag of the drag handle of the predefined set [id]. */
internal fun predefinedSetDragHandleTag(id: Long) = "predefined-set-drag-$id"

/**
 * The predefined sets of one exercise of a routine day (RTN-02), laid out like the Track tab: the entry fields of the
 * exercise's type with "Add" and "Clear" (or "Update" and "Delete" while a set is selected), and below them the sets
 * as numbered rows, a blank field shown as a dash. A row is selected by tapping it and moved by dragging its handle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PredefinedSetsScreen(
    state: PredefinedSetsUiState,
    actions: PredefinedSetsActions,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.exerciseName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(actions.onBack) },
            )
        },
    ) { padding ->
        if (!state.isLoading) {
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                EntryFields(state, actions)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (state.sets.isEmpty()) {
                    EmptyMessage(stringResource(R.string.predefined_sets_none))
                } else {
                    SetList(state, actions, Modifier.weight(1f))
                }
            }
        }
    }
    if (state.confirmingDelete) {
        val number = state.sets.indexOfFirst { it.id == state.selectedId } + 1
        ConfirmationDialog(
            title = stringResource(R.string.predefined_set_delete_title, number),
            message = stringResource(R.string.predefined_set_delete_message),
            confirmLabel = stringResource(R.string.routine_delete),
            dismissLabel = stringResource(R.string.routine_cancel),
            onConfirm = actions.onConfirmDelete,
            onDismiss = actions.onDismissDelete,
        )
    }
}

@Composable
private fun EntryFields(
    state: PredefinedSetsUiState,
    actions: PredefinedSetsActions,
) {
    val type = state.type
    val entry = state.entry
    Column(
        modifier = Modifier.fillMaxWidth().padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        // The fields of the exercise's type, in the order weight, reps, distance, time, as on the Track tab.
        if (type.hasWeight) {
            val unit =
                stringResource(
                    if (state.weightUnits == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds,
                )
            FieldRow(stringResource(R.string.training_weight_label, unit)) {
                OptionalNumberStepper(
                    value = entry.weight,
                    onValueChange = actions.onWeightChange,
                    increment = state.weightIncrement,
                    label = stringResource(R.string.training_weight),
                )
            }
        }
        if (type.hasReps) {
            FieldRow(stringResource(R.string.training_reps_label)) {
                OptionalNumberStepper(
                    value = entry.reps?.toDouble(),
                    onValueChange = actions.onRepsChange,
                    increment = Stepping.REPS_INCREMENT,
                    label = stringResource(R.string.training_reps),
                )
            }
        }
        if (type.hasDistance) {
            FieldRow(stringResource(R.string.training_distance_label)) {
                OptionalNumberStepper(
                    value = entry.distance,
                    onValueChange = actions.onDistanceChange,
                    increment = Stepping.distanceIncrement(entry.distanceUnit),
                    label = stringResource(R.string.training_distance),
                )
            }
            DistanceUnitChoice(selected = entry.distanceUnit, onSelect = actions.onDistanceUnitChange)
        }
        if (type.hasTime) {
            FieldRow(stringResource(R.string.training_time_label)) {
                OptionalTimeEntry(seconds = entry.durationSeconds, onSecondsChange = actions.onDurationChange)
            }
        }
        Text(
            text = stringResource(R.string.predefined_sets_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Buttons(isEditing = state.selectedId != null, actions = actions)
    }
}

@Composable
private fun Buttons(
    isEditing: Boolean,
    actions: PredefinedSetsActions,
) {
    val height = Modifier.heightIn(min = Spacing.MinTouchTarget)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        if (isEditing) {
            Button(onClick = actions.onUpdate, modifier = height) {
                Text(stringResource(R.string.predefined_set_update))
            }
            OutlinedButton(
                onClick = actions.onDelete,
                modifier = height,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.predefined_set_delete)) }
        } else {
            Button(onClick = actions.onAdd, modifier = height) { Text(stringResource(R.string.predefined_set_add)) }
            OutlinedButton(onClick = actions.onClear, modifier = height) {
                Text(stringResource(R.string.predefined_set_clear))
            }
        }
    }
}

@Composable
private fun SetList(
    state: PredefinedSetsUiState,
    actions: PredefinedSetsActions,
    modifier: Modifier,
) {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val formatter = remember(state.weightUnits, locale, labels) { SetFormatter(state.weightUnits, locale, labels) }
    val blank = stringResource(R.string.predefined_set_blank)
    val listState = rememberLazyListState()
    val storedIds = state.sets.map { it.id }
    val reorder = rememberDragReorderState(listState, storedIds, actions.onReorder)
    val byId = state.sets.associateBy { it.id }
    val rows = reorder.shownIds(storedIds).mapNotNull { byId[it] }
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        itemsIndexed(rows, key = { _, set -> set.id }) { index, set ->
            val number = index + 1
            SetRow(
                number = number,
                summary = formatter.format(set.values, state.type, blank),
                onClick = { actions.onSetClick(set.id) },
                modifier = Modifier.reorderableItem(reorder, set.id),
                isSelected = set.id == state.selectedId,
                trailing = {
                    DragHandle(reorder, set.id, modifier = Modifier.testTag(predefinedSetDragHandleTag(set.id)))
                },
                contentModifier =
                    Modifier.moveActions(
                        stringResource(R.string.predefined_set_move_up, number),
                        stringResource(R.string.predefined_set_move_down, number),
                        index,
                        rows.size,
                    ) { by -> actions.onMove(set.id, by) },
            )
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

@PreviewLightDark
@Composable
private fun PredefinedSetsScreenPreview() {
    SetsmithTheme {
        PredefinedSetsScreen(
            state =
                PredefinedSetsUiState(
                    isLoading = false,
                    exerciseName = "Flat Barbell Bench Press",
                    weightIncrement = 2.5,
                    sets =
                        listOf(
                            PredefinedSet(1, 1, 0, PredefinedSetValues(weightKg = 60.0, reps = 10)),
                            PredefinedSet(2, 1, 1, PredefinedSetValues(reps = 5)),
                            PredefinedSet(3, 1, 2, PredefinedSetValues.Blank),
                        ),
                    entry = PredefinedSetEntryUi(reps = 5),
                    selectedId = 2,
                ),
            actions = PredefinedSetsActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun PredefinedSetsScreenRunPreview() {
    SetsmithTheme {
        PredefinedSetsScreen(
            state =
                PredefinedSetsUiState(
                    isLoading = false,
                    exerciseName = "Running",
                    type = ExerciseType.DISTANCE_AND_TIME,
                    entry = PredefinedSetEntryUi(distance = 5.0, distanceUnit = DistanceUnit.KILOMETRES),
                ),
            actions = PredefinedSetsActions(),
        )
    }
}
