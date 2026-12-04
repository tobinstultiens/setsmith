package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CopyNaming
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.LocalDatePickResults
import io.github.tobinstultiens.setsmith.navigation.LocalExercisePickResults
import io.github.tobinstultiens.setsmith.navigation.LogRoutineDayKey
import io.github.tobinstultiens.setsmith.navigation.PickExerciseKey
import io.github.tobinstultiens.setsmith.navigation.RoutineDayKey
import io.github.tobinstultiens.setsmith.navigation.RoutineExerciseKey
import io.github.tobinstultiens.setsmith.navigation.RoutineKey
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.SupersetDialogActions

/**
 * The day's exercises are added through the pickers' results: the exercise picker and the calendar are opened in
 * pick mode with a request name of this day, and what they hand back is added here once, then taken out of the
 * results. Tapping an exercise opens its training screen on the key's day; "Log all" opens the review once the
 * ViewModel says so (RTN-03).
 */
@Composable
fun RoutineDayRoute(
    key: RoutineDayKey,
    viewModel: RoutineDayViewModel,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isFinished) {
        if (state.isFinished) onBack()
    }
    LaunchedEffect(state.openLog) {
        if (state.openLog) {
            viewModel.onLogOpened()
            onNavigate(LogRoutineDayKey(key.dayId, key.date))
        }
    }
    val exerciseRequest = exercisePickRequest(key)
    val workoutRequest = workoutPickRequest(key)
    PickResultsEffect(key, viewModel)
    RoutineDayScreen(
        state = state,
        actions =
            RoutineDayActions(
                onBack = onBack,
                onAddExercise = { onNavigate(PickExerciseKey(pickRequest = exerciseRequest)) },
                onAddFromWorkout = { onNavigate(CalendarKey(pickRequest = workoutRequest)) },
                onNoticeShown = viewModel::onNoticeShown,
                onExerciseClick = { onNavigate(TrainingKey(it.exerciseId, key.date)) },
                onSetsClick = { onNavigate(RoutineExerciseKey(it)) },
                onLongClick = viewModel::onLongClick,
                onToggleSelected = viewModel::onToggleSelected,
                onCloseSelection = viewModel::onCloseSelection,
                onSupersetClick = viewModel::onSupersetClick,
                onSupersetEdit = viewModel.supersets.editor::onOpen,
                supersetDialogs = supersetDialogActions(viewModel.supersets),
                onSupersetRefusedShown = viewModel::onSupersetRefusedShown,
                onLogAll = viewModel::onLogAllClick,
                onConfirmLog = viewModel::onConfirmLog,
                onDismissLogWarning = viewModel::onDismissLogWarning,
                onReorder = viewModel::onReorder,
                onMove = viewModel::onMove,
                onMoveClick = viewModel::onMoveClick,
                onMoveTo = viewModel::onMoveTo,
                onDismissMove = viewModel::onDismissMove,
                onRemove = viewModel::onRemove,
                onRename = viewModel::onRenameClick,
                onRenameChange = viewModel::onRenameChange,
                onSaveRename = viewModel::onSaveRename,
                onDismissRename = viewModel::onDismissRename,
                onDelete = viewModel::onDeleteClick,
                onConfirmDelete = viewModel::onConfirmDelete,
                onDismissDelete = viewModel::onDismissDelete,
            ),
    )
}

/** Adds what the exercise picker or the calendar handed back to the day [key] once, then takes it out of the results. */
@Composable
private fun PickResultsEffect(
    key: RoutineDayKey,
    viewModel: RoutineDayViewModel,
) {
    val exerciseRequest = exercisePickRequest(key)
    val workoutRequest = workoutPickRequest(key)
    val exercisePicks = LocalExercisePickResults.current
    val pickedExercise = exercisePicks.peek(exerciseRequest)
    LaunchedEffect(pickedExercise) {
        if (pickedExercise != null) {
            viewModel.onExercisePicked(pickedExercise)
            exercisePicks.consume(exerciseRequest)
        }
    }
    val datePicks = LocalDatePickResults.current
    val pickedDate = datePicks.peek(workoutRequest)
    LaunchedEffect(pickedDate) {
        if (pickedDate != null) {
            viewModel.onWorkoutPicked(pickedDate)
            datePicks.consume(workoutRequest)
        }
    }
}

/** The superset dialogs of a routine day go to the superset part of its ViewModel. */
private fun supersetDialogActions(supersets: RoutineDaySupersets) =
    SupersetDialogActions(
        onCreateNameChange = supersets.creation::onNameChange,
        onCreateColorChange = supersets.creation::onColorChange,
        onCreateConfirm = supersets.creation::onConfirm,
        onCreateDismiss = supersets.creation::onDismiss,
        onEditorNameChange = supersets.editor::onNameChange,
        onEditorColorChange = supersets.editor::onColorChange,
        onEditorRestAfterRoundChange = supersets.editor::onRestAfterRoundChange,
        onEditorSave = supersets.editor::onSave,
        onEditorRemove = supersets.editor::onRemove,
        onEditorDissolve = supersets.editor::onDissolve,
        onEditorDismiss = supersets.editor::onDismiss,
    )

/**
 * The review of "Log all" (RTN-03). Once the sets are logged the home screen opens on the day they were logged to,
 * and everything above it is closed.
 */
@Composable
fun LogRoutineDayRoute(
    key: LogRoutineDayKey,
    viewModel: LogRoutineDayViewModel,
    onBack: () -> Unit,
    onGoToDay: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isLogged) {
        if (state.isLogged) {
            viewModel.onLoggedShown()
            onGoToDay(key.date)
        }
    }
    LogRoutineDayScreen(
        state = state,
        actions =
            LogRoutineDayActions(
                onBack = onBack,
                onExerciseTickChange = viewModel::onExerciseTickChange,
                onSetTickChange = viewModel::onSetTickChange,
                onSetClick = viewModel::onSetClick,
                editor =
                    SetEntryActions(
                        onWeightChange = viewModel::onWeightChange,
                        onRepsChange = viewModel::onRepsChange,
                        onDistanceChange = viewModel::onDistanceChange,
                        onDistanceUnitChange = viewModel::onDistanceUnitChange,
                        onDurationChange = viewModel::onDurationChange,
                    ),
                onEditorDone = viewModel::onEditorDone,
                onEditorDismiss = viewModel::onEditorDismiss,
                onSave = viewModel::onSave,
                onNothingLoggedShown = viewModel::onNothingLoggedShown,
            ),
    )
}
