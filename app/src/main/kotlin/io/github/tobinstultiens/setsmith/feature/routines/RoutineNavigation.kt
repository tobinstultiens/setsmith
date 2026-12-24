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
import io.github.tobinstultiens.setsmith.navigation.RoutineExerciseKey
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.SupersetDialogActions

/** How the routine screens obtain their ViewModels: from Hilt in the app, built from fakes in tests. */
interface RoutineViewModels {
    @Composable
    fun routine(key: RoutinesKey): RoutineViewModel

    @Composable
    fun exercise(key: RoutineExerciseKey): PredefinedSetsViewModel

    @Composable
    fun log(key: LogRoutineDayKey): LogRoutineDayViewModel
}

/** The app's ViewModels, scoped to their navigation entry. */
object HiltRoutineViewModels : RoutineViewModels {
    @Composable
    override fun routine(key: RoutinesKey): RoutineViewModel =
        hiltViewModel<RoutineViewModel, RoutineViewModel.Factory> { it.create(key) }

    @Composable
    override fun exercise(key: RoutineExerciseKey): PredefinedSetsViewModel =
        hiltViewModel<PredefinedSetsViewModel, PredefinedSetsViewModel.Factory> { it.create(key) }

    @Composable
    override fun log(key: LogRoutineDayKey): LogRoutineDayViewModel =
        hiltViewModel<LogRoutineDayViewModel, LogRoutineDayViewModel.Factory> { it.create(key) }
}

/**
 * The routines' destinations: the routine screen with all its days (RTN-01), the predefined sets of one exercise of a
 * day (RTN-02) and the review of "Log all" (RTN-03). Each carries the day selected on the home screen; [onGoToDay]
 * opens the home screen on a day (an ISO date), as after "Log all".
 */
fun EntryProviderScope<NavKey>.routineEntries(
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    onGoToDay: (String) -> Unit,
    viewModels: RoutineViewModels = HiltRoutineViewModels,
) {
    entry<RoutinesKey> { key -> RoutineRoute(key, viewModels.routine(key), onNavigate, onBack) }
    entry<RoutineExerciseKey> { key -> PredefinedSetsRoute(viewModels.exercise(key), onBack) }
    entry<LogRoutineDayKey> { key -> LogRoutineDayRoute(key, viewModels.log(key), onBack, onGoToDay) }
}

/**
 * The routine screen. What the exercise picker or the calendar hands back is added to the day the picker was opened
 * for, once, then taken out of the results (the request names are those of this screen). Tapping an exercise opens
 * its training screen on the key's day; "Log all" opens the review once the ViewModel says so (RTN-03).
 */
@Composable
fun RoutineRoute(
    key: RoutinesKey,
    viewModel: RoutineViewModel,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.openLogDayId) {
        state.openLogDayId?.let {
            viewModel.onLogOpened()
            onNavigate(LogRoutineDayKey(it, key.date))
        }
    }
    PickResultsEffect(viewModel)
    val naming = rememberCopyNaming()
    RoutineScreen(state = state, actions = routineActions(key, viewModel, naming, onNavigate, onBack))
}

private fun routineActions(
    key: RoutinesKey,
    viewModel: RoutineViewModel,
    naming: CopyNaming,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) = RoutineActions(
    routine = routineLevelActions(viewModel, naming, onBack),
    days = dayActions(viewModel, onNavigate),
    exercises = exerciseActions(key, viewModel, onNavigate),
)

private fun routineLevelActions(
    viewModel: RoutineViewModel,
    naming: CopyNaming,
    onBack: () -> Unit,
) = RoutineLevelActions(
    onBack = onBack,
    onSelectRoutine = viewModel::onSelectRoutine,
    onNewRoutine = viewModel::onNewRoutineClick,
    onEditingChange = viewModel::onEditingChange,
    onEditName = viewModel::onEditNameClick,
    onNameChange = viewModel::onNameChange,
    onNotesChange = viewModel::onNotesChange,
    onSaveDraft = viewModel::onSaveDraft,
    onDismissDraft = viewModel::onDismissDraft,
    onCopy = { viewModel.onCopy(naming) },
    onCopyFailedShown = viewModel::onCopyFailedShown,
    onDelete = viewModel::onDeleteClick,
    onConfirmDelete = viewModel::onConfirmDelete,
    onDismissDelete = viewModel::onDismissDelete,
)

private fun dayActions(
    viewModel: RoutineViewModel,
    onNavigate: (NavKey) -> Unit,
) = DayActions(
    onAddDay = viewModel::onAddDayClick,
    onRenameDay = viewModel::onRenameDayClick,
    onDayNameChange = viewModel::onDayNameChange,
    onSaveDayName = viewModel::onSaveDayName,
    onDismissDayName = viewModel::onDismissDayName,
    onCopyDay = viewModel::onCopyDayClick,
    onCopyDayTo = viewModel::onCopyDayTo,
    onDismissCopyDay = viewModel::onDismissCopyDay,
    onDayCopyShown = viewModel::onDayCopyShown,
    onDeleteDay = viewModel::onDeleteDayClick,
    onConfirmDeleteDay = viewModel::onConfirmDeleteDay,
    onDismissDeleteDay = viewModel::onDismissDeleteDay,
    onReorderDays = viewModel::onReorderDays,
    onMoveDay = viewModel::onMoveDay,
    onAddExercise = {
        viewModel.onPickTarget(it)
        onNavigate(PickExerciseKey(pickRequest = EXERCISE_PICK_REQUEST))
    },
    onAddFromWorkout = {
        viewModel.onPickTarget(it)
        onNavigate(CalendarKey(pickRequest = WORKOUT_PICK_REQUEST))
    },
    onNoticeShown = viewModel::onNoticeShown,
    onLogAll = viewModel::onLogAllClick,
    onConfirmLog = viewModel::onConfirmLog,
    onDismissLogWarning = viewModel::onDismissLogWarning,
)

private fun exerciseActions(
    key: RoutinesKey,
    viewModel: RoutineViewModel,
    onNavigate: (NavKey) -> Unit,
) = ExerciseActions(
    onExerciseClick = { onNavigate(TrainingKey(it.exerciseId, key.date)) },
    onSetsClick = { onNavigate(RoutineExerciseKey(it)) },
    onReorder = viewModel::onReorderExercises,
    onMove = viewModel::onMoveExercise,
    onRemove = viewModel::onRemove,
    onMoveClick = viewModel::onMoveClick,
    onMoveTo = viewModel::onMoveTo,
    onDismissMove = viewModel::onDismissMove,
    onSelectClick = viewModel::onSelectClick,
    onToggleSelected = viewModel::onToggleSelected,
    onCloseSelection = viewModel::onCloseSelection,
    onSupersetClick = viewModel::onSupersetClick,
    onSupersetEdit = viewModel.supersets.editor::onOpen,
    supersetDialogs = supersetDialogActions(viewModel.supersets),
    onSupersetRefusedShown = viewModel::onSupersetRefusedShown,
)

/** Adds what the exercise picker or the calendar handed back to the screen's day once, then takes it out of the results. */
@Composable
private fun PickResultsEffect(viewModel: RoutineViewModel) {
    val exercisePicks = LocalExercisePickResults.current
    val pickedExercise = exercisePicks.peek(EXERCISE_PICK_REQUEST)
    LaunchedEffect(pickedExercise) {
        if (pickedExercise != null) {
            viewModel.onExercisePicked(pickedExercise)
            exercisePicks.consume(EXERCISE_PICK_REQUEST)
        }
    }
    val datePicks = LocalDatePickResults.current
    val pickedDate = datePicks.peek(WORKOUT_PICK_REQUEST)
    LaunchedEffect(pickedDate) {
        if (pickedDate != null) {
            viewModel.onWorkoutPicked(pickedDate)
            datePicks.consume(WORKOUT_PICK_REQUEST)
        }
    }
}

/** The superset dialogs go to the superset part of the ViewModel. */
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

/** The predefined sets of one routine exercise (RTN-02); the screen closes once the exercise is gone. */
@Composable
fun PredefinedSetsRoute(
    viewModel: PredefinedSetsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isFinished) {
        if (state.isFinished) onBack()
    }
    PredefinedSetsScreen(
        state = state,
        actions =
            PredefinedSetsActions(
                onBack = onBack,
                entry =
                    SetEntryActions(
                        onWeightChange = viewModel::onWeightChange,
                        onRepsChange = viewModel::onRepsChange,
                        onDistanceChange = viewModel::onDistanceChange,
                        onDistanceUnitChange = viewModel::onDistanceUnitChange,
                        onDurationChange = viewModel::onDurationChange,
                    ),
                plan =
                    PlanFormActions(
                        onRepsFromTyped = viewModel::onRepsFromTyped,
                        onRepsToTyped = viewModel::onRepsToTyped,
                        onRepsFromStep = viewModel::onRepsFromStep,
                        onRepsToStep = viewModel::onRepsToStep,
                        onEffortSelect = viewModel::onEffortSelect,
                        onDropToggle = viewModel::onDropToggle,
                        onUseForAll = viewModel::onUseForAllClick,
                        onConfirmUseForAll = viewModel::onConfirmUseForAll,
                        onDismissUseForAll = viewModel::onDismissUseForAll,
                    ),
                onAdd = viewModel::onAdd,
                onClear = viewModel::onClear,
                onSetClick = viewModel::onSetClick,
                onUpdate = viewModel::onUpdate,
                onDelete = viewModel::onDeleteClick,
                onConfirmDelete = viewModel::onConfirmDelete,
                onDismissDelete = viewModel::onDismissDelete,
                onReorder = viewModel::onReorder,
                onMove = viewModel::onMove,
            ),
    )
}

/** The request name under which the exercise picker hands an exercise to the routine screen. */
internal const val EXERCISE_PICK_REQUEST = "routine-exercise"

/** The request name under which the calendar hands the date of a workout to the routine screen. */
internal const val WORKOUT_PICK_REQUEST = "routine-workout"

/** Names copies "Push (copy)", then "Push (copy 2)", ..., in the app's language. */
@Composable
private fun rememberCopyNaming(): CopyNaming {
    val resources = LocalResources.current
    return remember(resources) {
        CopyNaming { original, number ->
            if (number == 1) {
                resources.getString(R.string.routine_copy_name, original)
            } else {
                resources.getString(R.string.routine_copy_name_numbered, original, number)
            }
        }
    }
}
