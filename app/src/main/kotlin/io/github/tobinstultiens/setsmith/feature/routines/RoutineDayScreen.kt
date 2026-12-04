package io.github.tobinstultiens.setsmith.feature.routines

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.DragHandle
import io.github.tobinstultiens.setsmith.core.ui.component.DragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SupersetCreateDialog
import io.github.tobinstultiens.setsmith.shared.SupersetEditorDialog
import io.github.tobinstultiens.setsmith.shared.SupersetHeader
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership

/** The test tag of the drag handle of the routine exercise [id]. */
internal fun exerciseDragHandleTag(id: Long) = "routine-exercise-drag-$id"

/** The test tag of the predefined sets button of the routine exercise [id]. */
internal fun exerciseSetsTag(id: Long) = "routine-exercise-sets-$id"

/**
 * One day of a routine: its exercises in order, each with its category; tapping one opens its training screen on the
 * day selected on the home screen (RTN-03), and the button at its end its predefined sets ("3 sets", or "Add sets"
 * without any; RTN-02). Moved by dragging the handle, and moved to another day or removed from its menu. A long press
 * starts selection mode, where selected exercises are grouped into a superset (RTN-03), shown as on the home screen:
 * the name above the first member and a bar in its colour beside each; tapping the name opens its editor. "Add
 * exercise" is in the top bar; "Add from workout", "Rename day" and "Delete day" in its menu; "Log all" at the bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineDayScreen(
    state: RoutineDayUiState,
    actions: RoutineDayActions,
) {
    val snackbar = rememberDayMessages(state, actions)
    // Back leaves selection mode before it leaves the screen.
    BackHandler(enabled = state.selection != null, onBack = actions.onCloseSelection)
    Scaffold(
        topBar = {
            val selection = state.selection
            if (selection != null) {
                SelectionTopBar(selection, actions)
            } else {
                DayTopBar(state.name, actions)
            }
        },
        bottomBar = {
            if (state.exercises.isNotEmpty() && state.selection == null) LogAllBar(actions.onLogAll)
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when {
            state.isLoading -> {
                Unit
            }

            state.exercises.isEmpty() -> {
                EmptyMessage(stringResource(R.string.routine_day_no_exercises), Modifier.padding(padding))
            }

            else -> {
                ExerciseList(state, actions, Modifier.padding(padding))
            }
        }
    }
    RoutineDayDialogs(state, actions)
    RoutineDaySupersetDialogs(state, actions)
}

@Composable
private fun ExerciseList(
    state: RoutineDayUiState,
    actions: RoutineDayActions,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val storedIds = state.exercises.map { it.id }
    val reorder = rememberDragReorderState(listState, storedIds, actions.onReorder)
    val byId = state.exercises.associateBy { it.id }
    val rows = reorder.shownIds(storedIds).mapNotNull { byId[it] }
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        items(rows, key = { it.id }) { row ->
            ExerciseItem(
                row = row,
                position = ItemPosition(rows.indexOf(row), rows.size, state.selection != null),
                canMove = state.otherDays.isNotEmpty(),
                reorder = reorder,
                actions = actions,
                modifier = Modifier.reorderableItem(reorder, row.id),
            )
        }
    }
}

/** Where a row is in the list, and whether selection mode is on. */
internal data class ItemPosition(
    val index: Int,
    val count: Int,
    val isSelecting: Boolean,
)

@Composable
private fun ExerciseItem(
    row: DayExerciseRow,
    position: ItemPosition,
    canMove: Boolean,
    reorder: DragReorderState,
    actions: RoutineDayActions,
    modifier: Modifier,
) {
    val moveToDay = stringResource(R.string.routine_exercise_move)
    val remove = stringResource(R.string.routine_exercise_remove)
    val colors = MaterialTheme.colorScheme
    val superset = row.superset
    // The row's own background, so a dragged row hides the rows it passes over.
    Column(modifier = modifier.fillMaxWidth().background(colors.background)) {
        if (superset != null && superset.exerciseIds.firstOrNull() == row.id) {
            SupersetHeader(superset, onClick = { actions.onSupersetEdit(superset.id) })
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .background(if (row.isSelected) colors.primaryContainer else Color.Transparent)
                    .supersetBar(superset?.color)
                    .let { if (superset != null) it.testTag(supersetBarTag(row.id)) else it },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            ExerciseLabel(row, position, actions, Modifier.weight(1f))
            SetsButton(row, actions.onSetsClick)
            // Moving needs another day to move to.
            val menu =
                listOfNotNull(
                    (moveToDay to { actions.onMoveClick(row.id) }).takeIf { canMove },
                    remove to { actions.onRemove(row.id) },
                )
            OverflowMenu(stringResource(R.string.routine_exercise_options, row.name), menu)
            DragHandle(reorder, row.id, Modifier.testTag(exerciseDragHandleTag(row.id)))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * The exercise's name and category, read as one item that opens the training screen (or selects in selection mode),
 * with the moves as its actions and a long press that selects.
 */
@Composable
private fun ExerciseLabel(
    row: DayExerciseRow,
    position: ItemPosition,
    actions: RoutineDayActions,
    modifier: Modifier,
) {
    val moveUp = stringResource(R.string.routine_exercise_move_up, row.name)
    val moveDown = stringResource(R.string.routine_exercise_move_down, row.name)
    val selectLabel = stringResource(R.string.routine_exercise_select)
    // The superset is said as well as shown: colour is never the only sign.
    val membership = supersetMembership(row.superset)
    Column(
        modifier =
            modifier
                // Name and category are read as one item that opens the training screen (or selects in
                // selection mode), with the moves as its actions.
                .combinedClickable(
                    role = Role.Button,
                    onClick = {
                        if (position.isSelecting) {
                            actions.onToggleSelected(
                                row.id,
                            )
                        } else {
                            actions.onExerciseClick(row)
                        }
                    },
                    onLongClick = { actions.onLongClick(row.id) },
                    onLongClickLabel = selectLabel,
                ).semantics(mergeDescendants = true) {
                    selected = row.isSelected
                    if (membership != null) stateDescription = membership
                }.moveActions(moveUp, moveDown, position.index, position.count) { actions.onMove(row.id, it) }
                .padding(start = Spacing.Lg, top = Spacing.Sm, bottom = Spacing.Sm),
    ) {
        Text(row.name, style = MaterialTheme.typography.bodyLarge)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            CategoryMarker(color = Color(row.categoryColor))
            Text(
                row.categoryName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RoutineDayDialogs(
    state: RoutineDayUiState,
    actions: RoutineDayActions,
) {
    state.renameDraft?.let { draft ->
        DayNameDialog(
            title = stringResource(R.string.routine_day_rename),
            draft = draft,
            onNameChange = actions.onRenameChange,
            onSave = actions.onSaveRename,
            onDismiss = actions.onDismissRename,
        )
    }
    state.movingId?.let { id ->
        val name =
            state.exercises
                .firstOrNull { it.id == id }
                ?.name
                .orEmpty()
        ChoiceDialog(
            title = stringResource(R.string.routine_exercise_move_title, name),
            choices = state.otherDays.map { it.id to it.name },
            onChoose = actions.onMoveTo,
            onDismiss = actions.onDismissMove,
        )
    }
    state.deletion?.let { deletion ->
        val count = deletion.exerciseCount
        val message =
            if (count == 0) {
                stringResource(R.string.routine_day_delete_message_empty)
            } else {
                stringResource(
                    R.string.routine_day_delete_message,
                    pluralStringResource(R.plurals.routine_exercise_count, count, count),
                )
            }
        ConfirmationDialog(
            title = stringResource(R.string.routine_day_delete_title, state.name),
            message =
                if (deletion.countsChanged) {
                    stringResource(R.string.routine_delete_changed) + "\n\n" + message
                } else {
                    message
                },
            confirmLabel = stringResource(R.string.routine_delete),
            dismissLabel = stringResource(R.string.routine_cancel),
            onConfirm = actions.onConfirmDelete,
            onDismiss = actions.onDismissDelete,
        )
    }
}

@PreviewLightDark
@Composable
private fun RoutineDayScreenPreview() {
    val pair = SupersetLabel(1, "Pull pair", 0xFF7B1FA2.toInt(), listOf(2, 3))
    SetsmithTheme {
        RoutineDayScreen(
            state =
                RoutineDayUiState(
                    isLoading = false,
                    name = "Upper",
                    exercises =
                        listOf(
                            DayExerciseRow(1, 1, "Flat Barbell Bench Press", "Chest", 0xFFD32F2F.toInt(), 3),
                            DayExerciseRow(2, 7, "Barbell Row", "Back", 0xFF1976D2.toInt(), 0, superset = pair),
                            DayExerciseRow(3, 8, "Pull-up", "Back", 0xFF1976D2.toInt(), 2, superset = pair),
                        ),
                    otherDays = listOf(RoutineDayRow(2, "Lower", 4)),
                ),
            actions = RoutineDayActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun RoutineDayScreenEmptyPreview() {
    SetsmithTheme {
        RoutineDayScreen(state = RoutineDayUiState(isLoading = false, name = "Upper"), actions = RoutineDayActions())
    }
}
