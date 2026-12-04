package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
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

/** The test tag of the drag handle of the routine exercise [id]. */
internal fun exerciseDragHandleTag(id: Long) = "routine-exercise-drag-$id"

/**
 * One day of a routine: its exercises in order, each with its category and its number of predefined sets (none
 * shown without any); tapping one opens its predefined sets (RTN-02). Moved by dragging the handle, and moved
 * to another day or removed from its menu. "Add exercise" is in the top bar; "Add from workout", "Rename day" and
 * "Delete day" in its menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineDayScreen(
    state: RoutineDayUiState,
    actions: RoutineDayActions,
) {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val onNoticeShown by rememberUpdatedState(actions.onNoticeShown)
    LaunchedEffect(state.addedFromWorkout) {
        val added = state.addedFromWorkout ?: return@LaunchedEffect
        val message =
            if (added == 0) {
                resources.getString(R.string.routine_day_workout_empty)
            } else {
                resources.getQuantityString(R.plurals.routine_day_workout_added, added, added)
            }
        // Cleared once shown: clearing it first would end this effect, and the message with it.
        snackbar.showSnackbar(message)
        onNoticeShown()
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(actions.onBack) },
                actions = {
                    IconButton(onClick = actions.onAddExercise) {
                        Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.routine_day_add_exercise))
                    }
                    OverflowMenu(
                        stringResource(R.string.action_more_options),
                        listOf(
                            stringResource(R.string.routine_day_add_from_workout) to actions.onAddFromWorkout,
                            stringResource(R.string.routine_day_rename) to actions.onRename,
                            stringResource(R.string.routine_day_delete) to actions.onDelete,
                        ),
                    )
                },
            )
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
                index = rows.indexOf(row),
                count = rows.size,
                canMove = state.otherDays.isNotEmpty(),
                reorder = reorder,
                actions = actions,
                modifier = Modifier.reorderableItem(reorder, row.id),
            )
        }
    }
}

@Composable
private fun ExerciseItem(
    row: DayExerciseRow,
    index: Int,
    count: Int,
    canMove: Boolean,
    reorder: DragReorderState,
    actions: RoutineDayActions,
    modifier: Modifier,
) {
    val moveUp = stringResource(R.string.routine_exercise_move_up, row.name)
    val moveDown = stringResource(R.string.routine_exercise_move_down, row.name)
    val moveToDay = stringResource(R.string.routine_exercise_move)
    val remove = stringResource(R.string.routine_exercise_remove)
    // The row's own background, so a dragged row hides the rows it passes over.
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    // Name, category and sets are read as one item that opens the sets, with the moves as its actions.
                    .clickable { actions.onExerciseClick(row.id) }
                    .semantics(mergeDescendants = true) {}
                    .moveActions(moveUp, moveDown, index, count) { actions.onMove(row.id, it) }
                    .padding(start = Spacing.Lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Column(modifier = Modifier.weight(1f).padding(vertical = Spacing.Sm)) {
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
                    if (row.setCount > 0) {
                        Text(
                            pluralStringResource(R.plurals.routine_exercise_sets, row.setCount, row.setCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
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
    SetsmithTheme {
        RoutineDayScreen(
            state =
                RoutineDayUiState(
                    isLoading = false,
                    name = "Upper",
                    exercises =
                        listOf(
                            DayExerciseRow(1, 1, "Flat Barbell Bench Press", "Chest", 0xFFD32F2F.toInt(), 3),
                            DayExerciseRow(2, 7, "Barbell Row", "Back", 0xFF1976D2.toInt(), 0),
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
