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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.DragHandle
import io.github.tobinstultiens.setsmith.core.ui.component.DragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The test tag of the drag handle of the day [id]. */
internal fun dayDragHandleTag(id: Long) = "routine-day-drag-$id"

/**
 * One routine: its notes, then its days in order, each with its number of exercises; a day opens on a tap and is
 * moved by dragging its handle. "Add day" is in the top bar; Edit, Copy and Delete in its menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineScreen(
    state: RoutineUiState,
    actions: RoutineActions,
) {
    val snackbar = remember { SnackbarHostState() }
    val copyFailed = stringResource(R.string.routine_copy_failed)
    val onCopyFailedShown by rememberUpdatedState(actions.onCopyFailedShown)
    LaunchedEffect(state.copyFailed) {
        // Cleared once shown: clearing it first would end this effect, and the message with it.
        if (state.copyFailed) {
            snackbar.showSnackbar(copyFailed)
            onCopyFailedShown()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(actions.onBack) },
                actions = {
                    IconButton(onClick = actions.onAddDay) {
                        Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.routine_add_day))
                    }
                    OverflowMenu(
                        stringResource(R.string.action_more_options),
                        listOf(
                            stringResource(R.string.routine_edit) to actions.onEdit,
                            stringResource(R.string.routine_copy) to actions.onCopy,
                            stringResource(R.string.routine_delete) to actions.onDelete,
                        ),
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!state.isLoading) RoutineContent(state, actions, Modifier.padding(padding))
    }
    RoutineDialogs(state, actions)
}

@Composable
private fun RoutineContent(
    state: RoutineUiState,
    actions: RoutineActions,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val storedIds = state.days.map { it.id }
    val reorder = rememberDragReorderState(listState, storedIds, actions.onReorderDays)
    val byId = state.days.associateBy { it.id }
    val rows = reorder.shownIds(storedIds).mapNotNull { byId[it] }
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        if (state.notes.isNotEmpty()) {
            item(key = "notes") {
                Text(
                    state.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
                )
            }
        }
        if (rows.isEmpty()) {
            item(key = "empty") {
                EmptyMessage(stringResource(R.string.routine_no_days), Modifier.padding(top = Spacing.Xl))
            }
        }
        items(rows, key = { it.id }) { day ->
            DayItem(
                day = day,
                index = rows.indexOf(day),
                count = rows.size,
                reorder = reorder,
                actions = actions,
                modifier = Modifier.reorderableItem(reorder, day.id),
            )
        }
    }
}

@Composable
private fun DayItem(
    day: RoutineDayRow,
    index: Int,
    count: Int,
    reorder: DragReorderState,
    actions: RoutineActions,
    modifier: Modifier,
) {
    val moveUp = stringResource(R.string.routine_day_move_up, day.name)
    val moveDown = stringResource(R.string.routine_day_move_down, day.name)
    // The row's own background, so a dragged row hides the rows it passes over.
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(role = Role.Button) { actions.onDayClick(day.id) }
                    .moveActions(moveUp, moveDown, index, count) { actions.onMoveDay(day.id, it) }
                    .padding(start = Spacing.Lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Column(modifier = Modifier.weight(1f).padding(vertical = Spacing.Sm)) {
                Text(day.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    pluralStringResource(R.plurals.routine_exercise_count, day.exerciseCount, day.exerciseCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DragHandle(reorder, day.id, Modifier.testTag(dayDragHandleTag(day.id)))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun RoutineDialogs(
    state: RoutineUiState,
    actions: RoutineActions,
) {
    state.draft?.let { draft ->
        RoutineEditorDialog(
            draft = draft,
            onNameChange = actions.onNameChange,
            onNotesChange = actions.onNotesChange,
            onSave = actions.onSaveDraft,
            onDismiss = actions.onDismissDraft,
        )
    }
    state.dayDraft?.let { draft ->
        DayNameDialog(
            title = stringResource(R.string.routine_add_day),
            draft = draft,
            onNameChange = actions.onDayNameChange,
            onSave = actions.onSaveDay,
            onDismiss = actions.onDismissDayDraft,
        )
    }
    state.deletion?.let { deletion ->
        val contents = deletion.contents
        val message =
            if (contents.dayCount == 0) {
                stringResource(R.string.routine_delete_message_empty)
            } else {
                stringResource(
                    R.string.routine_delete_message,
                    pluralStringResource(R.plurals.routine_delete_days, contents.dayCount, contents.dayCount),
                    pluralStringResource(
                        R.plurals.routine_delete_exercises,
                        contents.exerciseCount,
                        contents.exerciseCount,
                    ),
                )
            }
        ConfirmationDialog(
            title = stringResource(R.string.routine_delete_title, state.name),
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
private fun RoutineScreenPreview() {
    SetsmithTheme {
        RoutineScreen(
            state =
                RoutineUiState(
                    isLoading = false,
                    name = "Upper / Lower",
                    notes = "Deload every fourth week.",
                    days = listOf(RoutineDayRow(1, "Upper", 5), RoutineDayRow(2, "Lower", 1)),
                ),
            actions = RoutineActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun RoutineScreenEmptyPreview() {
    SetsmithTheme {
        RoutineScreen(state = RoutineUiState(isLoading = false, name = "Push"), actions = RoutineActions())
    }
}

@PreviewLightDark
@Composable
private fun RoutineDeletePreview() {
    SetsmithTheme {
        RoutineScreen(
            state =
                RoutineUiState(
                    isLoading = false,
                    name = "Push",
                    deletion =
                        RoutineDeletionUi(
                            RoutineContents(dayCount = 2, exerciseCount = 7),
                            countsChanged = false,
                        ),
                ),
            actions = RoutineActions(),
        )
    }
}
