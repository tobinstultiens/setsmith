package io.github.tobinstultiens.setsmith.feature.routines

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryAction
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionRow
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SupersetLabel

/** The test tag of the list of day blocks. */
internal const val ROUTINE_LIST_TAG = "routine-list"

/** The test tag of the title that opens the list of routines. */
internal const val ROUTINE_TITLE_TAG = "routine-title"

/**
 * One routine on one screen (RTN-01), as in the example screen 7: a one-line top bar with the routine's name and a caret
 * that opens the list of routines (and "New routine"), a pencil (edit mode) and an overflow with copy, delete and
 * "New routine"; the routine's notes under the bar; then one block per day on the tinted page, each with "Log all" and
 * its exercises. Edit mode (announced to TalkBack) adds reordering by pressing and holding, the day and exercise
 * menus, "Add exercise" and "Add day". With no routine it offers to create one.
 */
@Composable
fun RoutineScreen(
    state: RoutineUiState,
    actions: RoutineActions,
) {
    val snackbar = rememberRoutineMessages(state, actions)
    // Back leaves selection mode, then edit mode, before it leaves the screen.
    BackHandler(enabled = state.selection != null) { actions.exercises.onCloseSelection() }
    BackHandler(enabled = state.isEditing && state.selection == null) { actions.routine.onEditingChange(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        topBar = {
            if (state.selection != null) SelectionTopBar(state.selection, actions) else RoutineTopBar(state, actions)
        },
        bottomBar = { state.selection?.let { SelectionBar(it, actions.exercises) } },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> Unit
            state.routineId == null -> NoRoutines(actions.routine.onNewRoutine, modifier)
            else -> RoutineContent(state, actions, modifier)
        }
    }
    RoutineScreenDialogs(state, actions)
}

@Composable
private fun RoutineTopBar(
    state: RoutineUiState,
    actions: RoutineActions,
) {
    val routine = actions.routine
    var switcherOpen by rememberSaveable { mutableStateOf(false) }
    val hasRoutine = state.routineId != null
    val title = if (hasRoutine) state.name else stringResource(R.string.destination_routines)
    Box {
        OneLineTopBar(
            title = title,
            modifier = Modifier.testTag(ROUTINE_TITLE_TAG),
            navigationIcon = { BackButton(routine.onBack) },
            onTitleClick = { switcherOpen = true }.takeIf { hasRoutine },
            titleClickLabel = stringResource(R.string.routine_switch_label, title),
            actions =
                if (hasRoutine) {
                    listOf(
                        if (state.isEditing) {
                            TopBarAction(
                                SetsmithIcons.Check,
                                stringResource(R.string.routine_edit_done),
                            ) { routine.onEditingChange(false) }
                        } else {
                            TopBarAction(
                                SetsmithIcons.Edit,
                                stringResource(R.string.routine_edit),
                            ) { routine.onEditingChange(true) }
                        },
                    )
                } else {
                    emptyList()
                },
            overflow = { RoutineMenu(hasRoutine, routine) },
        )
        RoutineSwitcher(
            routines = state.routines,
            expanded = switcherOpen,
            onDismiss = { switcherOpen = false },
            onSelect = {
                switcherOpen = false
                routine.onSelectRoutine(it)
            },
            onNew = {
                switcherOpen = false
                routine.onNewRoutine()
            },
        )
    }
}

@Composable
private fun RoutineMenu(
    hasRoutine: Boolean,
    actions: RoutineLevelActions,
) {
    val new = stringResource(R.string.routine_menu_new) to actions.onNewRoutine
    OverflowMenu(
        stringResource(R.string.action_more_options),
        if (hasRoutine) {
            listOf(
                stringResource(R.string.routine_menu_copy) to actions.onCopy,
                stringResource(R.string.routine_menu_delete) to actions.onDelete,
                new,
            )
        } else {
            listOf(new)
        },
    )
}

/** The menu of the title: every routine with the shown one marked, then "New routine". */
@Composable
private fun RoutineSwitcher(
    routines: List<RoutineChoice>,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit,
    onNew: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(Spacing.Xl * 2, 0.dp),
    ) {
        for (routine in routines) {
            DropdownMenuItem(
                text = { Text(routine.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    // The shown routine is marked by a check, which TalkBack reads as selected.
                    if (routine.isCurrent) Icon(SetsmithIcons.Check, contentDescription = null)
                },
                onClick = { onSelect(routine.id) },
                modifier = Modifier.semantics { selected = routine.isCurrent },
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.routine_menu_new)) },
            onClick = onNew,
        )
    }
}

@Composable
private fun SelectionTopBar(
    selection: DaySelectionUi,
    actions: RoutineActions,
) {
    Column {
        OneLineTopBar(
            title = stringResource(R.string.routine_selection_title, selection.count),
            navigationIcon = {
                IconButton(onClick = actions.exercises.onCloseSelection) {
                    Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.routine_day_selection_close))
                }
            },
        )
        Text(
            text = stringResource(R.string.routine_day_superset_rule),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(Spacing.Lg),
        )
        HorizontalDivider()
    }
}

/** "Superset" or "Add to superset" with its rule at the bottom, while exercises are selected. */
@Composable
private fun SelectionBar(
    selection: DaySelectionUi,
    actions: ExerciseActions,
) {
    val label =
        if (selection.supersetAction is SupersetSelection.AddTo) {
            R.string.routine_day_add_to_superset
        } else {
            R.string.routine_day_superset
        }
    Surface(color = MaterialTheme.colorScheme.surface) {
        PrimaryActionRow(
            first =
                PrimaryAction(
                    label = stringResource(label),
                    onClick = actions.onSupersetClick,
                    enabled = selection.supersetAction != SupersetSelection.None,
                ),
        )
    }
}

@Composable
private fun NoRoutines(
    onNew: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(Spacing.Lg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.routines_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onNew,
            modifier = Modifier.padding(top = Spacing.Lg).heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(stringResource(R.string.routines_add))
        }
    }
}

@Composable
private fun RoutineContent(
    state: RoutineUiState,
    actions: RoutineActions,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val storedIds = state.days.map { it.id }
    val reorder = rememberDragReorderState(listState, storedIds, actions.days.onReorderDays)
    val byId = state.days.associateBy { it.id }
    val shownDays = reorder.shownIds(storedIds).mapNotNull { byId[it] }
    Column(modifier = modifier.fillMaxSize()) {
        RoutineHeader(state, actions.routine)
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag(ROUTINE_LIST_TAG)) {
            item(key = "top-gap") { Box(Modifier.padding(top = Spacing.Md)) }
            if (shownDays.isEmpty()) {
                item(key = "empty") {
                    EmptyMessage(
                        stringResource(if (state.isEditing) R.string.routine_no_days_edit else R.string.routine_no_days),
                        Modifier.padding(top = Spacing.Xl),
                    )
                }
            }
            items(shownDays, key = { it.id }) { day ->
                val index = shownDays.indexOf(day)
                DayBlockItem(
                    day = day,
                    place = DayPlace(index, shownDays.size, state.isEditing, state.selection),
                    reorder = reorder,
                    state = state,
                    actions = actions,
                    modifier = Modifier.reorderableItem(reorder, day.id).padding(bottom = Spacing.Md),
                )
            }
            item(key = "footer") { RoutineFooter(state.isEditing && state.selection == null, actions.days.onAddDay) }
        }
    }
}

/** The routine's notes on up to two lines; in edit mode also the hint and the row that edits name and notes. */
@Composable
private fun RoutineHeader(
    state: RoutineUiState,
    actions: RoutineLevelActions,
) {
    val showEdit = state.isEditing && state.selection == null
    if (state.notes.isEmpty() && !showEdit) return
    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        if (showEdit) {
            // Announced when edit mode starts; it also says how to move things.
            Text(
                stringResource(R.string.routine_edit_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (state.notes.isNotEmpty()) {
            Text(
                state.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = Spacing.Lg, end = Spacing.Lg, top = Spacing.Sm, bottom = Spacing.Md),
            )
        }
        if (showEdit) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.MinTouchTarget)
                        .clickable(role = Role.Button, onClick = actions.onEditName)
                        .padding(horizontal = Spacing.Lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.routine_edit_name_notes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Icon(SetsmithIcons.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** What "Log all" does, outside edit mode; in edit mode "Add day". */
@Composable
private fun RoutineFooter(
    isEditing: Boolean,
    onAddDay: () -> Unit,
) {
    if (isEditing) {
        TextButton(
            onClick = onAddDay,
            modifier = Modifier.padding(horizontal = Spacing.Md).heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(stringResource(R.string.routine_add_day))
        }
    } else {
        Text(
            stringResource(R.string.routine_log_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.Xl + Spacing.Xs, vertical = Spacing.Xs),
        )
    }
}

private val previewPair = SupersetLabel(1, "Pull pair", 0xFF7B1FA2.toInt(), listOf(2, 3))

private val previewState =
    RoutineUiState(
        isLoading = false,
        routines = listOf(RoutineChoice(1, "Upper Lower", true), RoutineChoice(2, "Push Pull Legs", false)),
        routineId = 1,
        name = "Upper Lower",
        notes = "Four days a week",
        days =
            listOf(
                DayBlock(
                    1,
                    "Upper",
                    listOf(
                        DayExerciseRow(1, 1, "Barbell Bench Press", "Chest", 0xFFE53935.toInt(), 3),
                        DayExerciseRow(2, 7, "Barbell Row", "Back", 0xFF1E88E5.toInt(), 3, superset = previewPair),
                        DayExerciseRow(3, 8, "Pull-up", "Back", 0xFF1E88E5.toInt(), 0, superset = previewPair),
                    ),
                ),
                DayBlock(2, "Lower", listOf(DayExerciseRow(4, 9, "Barbell Squat", "Legs", 0xFF6D4C41.toInt(), 4))),
            ),
    )

@PreviewLightDark
@Composable
private fun RoutineScreenPreview() {
    SetsmithTheme { RoutineScreen(state = previewState, actions = RoutineActions()) }
}

@PreviewLightDark
@Composable
private fun RoutineScreenEditPreview() {
    SetsmithTheme { RoutineScreen(state = previewState.copy(isEditing = true), actions = RoutineActions()) }
}

@PreviewLightDark
@Composable
private fun RoutineScreenEmptyPreview() {
    SetsmithTheme { RoutineScreen(state = RoutineUiState(isLoading = false), actions = RoutineActions()) }
}
