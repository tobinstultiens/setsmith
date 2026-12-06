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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.PlanSummary
import io.github.tobinstultiens.setsmith.core.domain.calc.RepRangeEntry
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.DragHandle
import io.github.tobinstultiens.setsmith.core.ui.component.FormMenuItem
import io.github.tobinstultiens.setsmith.core.ui.component.FormTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.rememberPlanSummaryFormatter

/** The test tag of the drag handle of the predefined set [id]. */
internal fun predefinedSetDragHandleTag(id: Long) = "predefined-set-drag-$id"

/**
 * The predefined sets of one exercise of a routine day (RTN-02), laid out like the Track tab: the plan form of the
 * exercise's type ([PlanFields], EFF-04), and below them the sets as numbered rows with their plan ("– kg × 8–12 reps",
 * "@8", "then drop to 70%, 50%"), a blank field shown as a dash. A row is selected by tapping it and moved by
 * dragging its handle. The top bar names the exercise with the routine and day under it; its menu holds "Use for all
 * sets", which asks first.
 */
@Composable
fun PredefinedSetsScreen(
    state: PredefinedSetsUiState,
    actions: PredefinedSetsActions,
) {
    val menu =
        listOf(
            FormMenuItem(
                stringResource(R.string.plan_use_for_all),
                actions.plan.onUseForAll,
                enabled = state.canUseForAll,
            ),
        )
    Scaffold(
        topBar = {
            FormTopBar(
                title = state.exerciseName,
                onBack = actions.onBack,
                // Add and Update are the buttons under the fields (EFF-04): the top bar has no Save.
                onSave = null,
                menu = menu,
                subtitle =
                    stringResource(R.string.plan_subtitle, state.routineName, state.dayName)
                        .takeIf { state.routineName.isNotEmpty() || state.dayName.isNotEmpty() },
            )
        },
    ) { padding ->
        if (!state.isLoading) {
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                PlanFields(state, actions)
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
    if (state.confirmingUseForAll) {
        ConfirmationDialog(
            title = pluralStringResource(R.plurals.plan_use_for_all_title, state.sets.size, state.sets.size),
            message = stringResource(R.string.plan_use_for_all_message),
            confirmLabel = stringResource(R.string.plan_use_for_all_confirm),
            dismissLabel = stringResource(R.string.routine_cancel),
            onConfirm = actions.plan.onConfirmUseForAll,
            onDismiss = actions.plan.onDismissUseForAll,
        )
    }
}

@Composable
private fun SetList(
    state: PredefinedSetsUiState,
    actions: PredefinedSetsActions,
    modifier: Modifier,
) {
    val formatter = rememberPlanSummaryFormatter(state.weightUnits)
    val listState = rememberLazyListState()
    val storedIds = state.sets.map { it.id }
    val reorder = rememberDragReorderState(listState, storedIds, actions.onReorder)
    val byId = state.sets.associateBy { it.id }
    val summaries = state.sets.zip(state.summaries).associate { (set, summary) -> set.id to summary }
    val rows = reorder.shownIds(storedIds).mapNotNull { byId[it] }
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        itemsIndexed(rows, key = { _, set -> set.id }) { index, set ->
            val number = index + 1
            val line = formatter.format(summaries.getValue(set.id), state.type)
            SetRow(
                number = number,
                summary = line.text,
                detail = line.detail,
                endMark = line.mark,
                endMarkSpoken = line.markSpoken,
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
                    routineName = "Upper Lower",
                    dayName = "Upper",
                    range = RepRangeEntry(8, 12),
                    effort = Effort.of(8),
                    showEffort = true,
                    dropOptions = listOf(70, 50, 30),
                    summaries =
                        listOf(
                            PlanSummary(PredefinedSetValues(weightKg = 60.0, reps = 10), null, null, emptyList()),
                            PlanSummary(PredefinedSetValues(reps = 8), RepRange.of(8, 12), Effort.of(8), listOf(50)),
                            PlanSummary(PredefinedSetValues.Blank, null, null, emptyList()),
                        ),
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
