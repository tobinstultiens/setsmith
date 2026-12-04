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

@Composable
internal fun SelectionTopBar(
    selection: DaySelectionUi,
    actions: RoutineActions,
) {
    Column {
        OneLineTopBar(
            title = stringResource(R.string.routine_selection_title, selection.count),
            navigationIcon = {
                IconButton(onClick = actions.exercises.onCloseSelection) {
                    Icon(
                        SetsmithIcons.ArrowBack,
                        contentDescription = stringResource(R.string.routine_day_selection_close),
                    )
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
internal fun SelectionBar(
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
internal fun NoRoutines(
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

/** The routine's notes on up to two lines; in edit mode also the hint and the row that edits name and notes. */
@Composable
internal fun RoutineHeader(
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
                modifier =
                    Modifier.padding(
                        start = Spacing.Lg,
                        end = Spacing.Lg,
                        top = Spacing.Sm,
                        bottom = Spacing.Md,
                    ),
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
internal fun RoutineFooter(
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
