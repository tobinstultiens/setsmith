package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.shared.SupersetCreateDialog
import io.github.tobinstultiens.setsmith.shared.SupersetEditorDialog

/** Every dialog of the routine screen that is open in [state]. */
@Composable
internal fun RoutineScreenDialogs(
    state: RoutineUiState,
    actions: RoutineActions,
) {
    state.draft?.let { draft ->
        RoutineEditorDialog(
            draft = draft,
            onNameChange = actions.routine.onNameChange,
            onNotesChange = actions.routine.onNotesChange,
            onSave = actions.routine.onSaveDraft,
            onDismiss = actions.routine.onDismissDraft,
        )
    }
    state.dayName?.let { day ->
        DayNameDialog(
            title =
                stringResource(
                    if (day.dayId == null) R.string.routine_add_day else R.string.routine_day_rename,
                ),
            draft = day.draft,
            onNameChange = actions.days.onDayNameChange,
            onSave = actions.days.onSaveDayName,
            onDismiss = actions.days.onDismissDayName,
        )
    }
    state.movingId?.let { id -> MoveDialog(state, id, actions.exercises) }
    DeleteDayDialog(state.dayDeletion, actions.days)
    DeleteRoutineDialog(state, actions.routine)
    SupersetDialogs(state, actions)
    LogWarningDialog(state, actions.days)
}

@Composable
private fun MoveDialog(
    state: RoutineUiState,
    id: Long,
    actions: ExerciseActions,
) {
    val day = state.days.firstOrNull { block -> block.exercises.any { it.id == id } } ?: return
    val name = day.exercises.first { it.id == id }.name
    ChoiceDialog(
        title = stringResource(R.string.routine_exercise_move_title, name),
        choices = state.otherDays(day.id).map { it.id to it.name },
        onChoose = actions.onMoveTo,
        onDismiss = actions.onDismissMove,
    )
}

@Composable
private fun DeleteDayDialog(
    deletion: DayDeletionUi?,
    actions: DayActions,
) {
    if (deletion == null) return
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
        title = stringResource(R.string.routine_day_delete_title, deletion.name),
        message =
            if (deletion.countsChanged) {
                stringResource(R.string.routine_delete_changed) + "\n\n" + message
            } else {
                message
            },
        confirmLabel = stringResource(R.string.routine_delete),
        dismissLabel = stringResource(R.string.routine_cancel),
        onConfirm = actions.onConfirmDeleteDay,
        onDismiss = actions.onDismissDeleteDay,
    )
}

@Composable
private fun DeleteRoutineDialog(
    state: RoutineUiState,
    actions: RoutineLevelActions,
) {
    val deletion = state.deletion ?: return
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

/** The superset dialogs of the days (RTN-03). */
@Composable
private fun SupersetDialogs(
    state: RoutineUiState,
    actions: RoutineActions,
) {
    state.supersets.create?.let { SupersetCreateDialog(it, actions.exercises.supersetDialogs) }
    state.supersets.editor?.let {
        SupersetEditorDialog(
            it,
            actions.exercises.supersetDialogs,
            showJump = false,
            removeNote = R.string.routine_superset_remove_note,
        )
    }
}

/** The question before "Log all" when the selected day already has some of the day's exercises. */
@Composable
private fun LogWarningDialog(
    state: RoutineUiState,
    actions: DayActions,
) {
    val warning = state.logWarning
    val date = state.date
    if (warning == null || date == null) return
    val locale = LocalLocale.current.platformLocale
    ConfirmationDialog(
        title = stringResource(R.string.routine_day_log_warning_title),
        message =
            pluralStringResource(
                R.plurals.routine_day_log_warning_message,
                warning.logged,
                warning.logged,
                dayLabel(date, locale),
            ),
        confirmLabel = stringResource(R.string.routine_day_log_anyway),
        dismissLabel = stringResource(R.string.routine_cancel),
        onConfirm = actions.onConfirmLog,
        onDismiss = actions.onDismissLogWarning,
    )
}

/**
 * Shows the screen's messages once each in a snackbar of the returned host: that a copy could not be named, what
 * "Add from workout" added, and that a superset change was refused.
 */
@Composable
internal fun rememberRoutineMessages(
    state: RoutineUiState,
    actions: RoutineActions,
): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val onCopyFailedShown by rememberUpdatedState(actions.routine.onCopyFailedShown)
    val onNoticeShown by rememberUpdatedState(actions.days.onNoticeShown)
    val onRefusedShown by rememberUpdatedState(actions.exercises.onSupersetRefusedShown)
    // Each is cleared once shown: clearing it first would end its effect, and the message with it.
    LaunchedEffect(state.copyFailed) {
        if (!state.copyFailed) return@LaunchedEffect
        snackbar.showSnackbar(resources.getString(R.string.routine_copy_failed))
        onCopyFailedShown()
    }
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
        snackbar.showSnackbar(message)
        onNoticeShown()
    }
    return snackbar
}
