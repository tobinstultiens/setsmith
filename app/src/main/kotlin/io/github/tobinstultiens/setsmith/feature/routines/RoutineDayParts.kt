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

/** The top bar outside selection mode: back, the day's name, "Add exercise" and the day's menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayTopBar(
    name: String,
    actions: RoutineDayActions,
) {
    TopAppBar(
        title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
}

/**
 * Shows the day's messages once each in a snackbar of the returned host: what "Add from workout" added, and that a
 * superset change was refused.
 */
@Composable
internal fun rememberDayMessages(
    state: RoutineDayUiState,
    actions: RoutineDayActions,
): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val onNoticeShown by rememberUpdatedState(actions.onNoticeShown)
    val onRefusedShown by rememberUpdatedState(actions.onSupersetRefusedShown)
    LaunchedEffect(state.supersets.refused) {
        if (!state.supersets.refused) return@LaunchedEffect
        snackbar.showSnackbar(resources.getString(R.string.routine_superset_refused))
        onRefusedShown()
    }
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
    return snackbar
}

/** "Log all" at the bottom (RTN-03). */
@Composable
internal fun LogAllBar(onLogAll: () -> Unit) {
    Surface(tonalElevation = Spacing.Xs) {
        Button(
            onClick = onLogAll,
            modifier = Modifier.fillMaxWidth().padding(Spacing.Lg).heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(stringResource(R.string.routine_day_log_all))
        }
    }
}

/** The predefined sets of the exercise (RTN-02): "3 sets", or "Add sets" without any. */
@Composable
internal fun SetsButton(
    row: DayExerciseRow,
    onClick: (Long) -> Unit,
) {
    val label =
        if (row.setCount > 0) {
            pluralStringResource(R.plurals.routine_exercise_sets, row.setCount, row.setCount)
        } else {
            stringResource(R.string.routine_exercise_sets_add)
        }
    val description =
        if (row.setCount > 0) {
            stringResource(R.string.routine_exercise_sets_description, row.name, label)
        } else {
            stringResource(R.string.routine_exercise_sets_add_description, row.name)
        }
    TextButton(
        onClick = { onClick(row.id) },
        modifier =
            Modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .testTag(exerciseSetsTag(row.id))
                .semantics { contentDescription = description },
    ) {
        Text(label)
    }
}

/** The top bar in selection mode: close, how many are selected, and "Superset" or "Add to superset" with its rule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionTopBar(
    selection: DaySelectionUi,
    actions: RoutineDayActions,
) {
    Column {
        TopAppBar(
            title = {
                Text(pluralStringResource(R.plurals.routine_day_selection_title, selection.count, selection.count))
            },
            navigationIcon = {
                IconButton(onClick = actions.onCloseSelection) {
                    Icon(
                        SetsmithIcons.ArrowBack,
                        contentDescription = stringResource(R.string.routine_day_selection_close),
                    )
                }
            },
            actions = {
                TextButton(
                    onClick = actions.onSupersetClick,
                    enabled = selection.supersetAction != SupersetSelection.None,
                    modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                ) {
                    Text(
                        stringResource(
                            if (selection.supersetAction is SupersetSelection.AddTo) {
                                R.string.routine_day_add_to_superset
                            } else {
                                R.string.routine_day_superset
                            },
                        ),
                    )
                }
            },
        )
        Text(
            text = stringResource(R.string.routine_day_superset_rule),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
        )
        HorizontalDivider()
    }
}

/** The superset dialogs and the question before "Log all" when the day already has some of the exercises. */
@Composable
internal fun RoutineDaySupersetDialogs(
    state: RoutineDayUiState,
    actions: RoutineDayActions,
) {
    state.supersets.create?.let { SupersetCreateDialog(it, actions.supersetDialogs) }
    state.supersets.editor?.let {
        SupersetEditorDialog(
            it,
            actions.supersetDialogs,
            showJump = false,
            removeNote = R.string.routine_superset_remove_note,
        )
    }
    val warning = state.logWarning
    val date = state.date
    if (warning != null && date != null) {
        val locale = LocalLocale.current.platformLocale
        ConfirmationDialog(
            title = stringResource(R.string.routine_day_log_warning_title),
            message =
                pluralStringResource(
                    R.plurals.routine_day_log_warning_message,
                    warning,
                    warning,
                    dayLabel(date, locale),
                ),
            confirmLabel = stringResource(R.string.routine_day_log_anyway),
            dismissLabel = stringResource(R.string.routine_cancel),
            onConfirm = actions.onConfirmLog,
            onDismiss = actions.onDismissLogWarning,
        )
    }
}
