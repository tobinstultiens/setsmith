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

/** How the routine screens obtain their ViewModels: from Hilt in the app, built from fakes in tests. */
interface RoutineViewModels {
    @Composable
    fun list(): RoutineListViewModel

    @Composable
    fun routine(key: RoutineKey): RoutineViewModel

    @Composable
    fun day(key: RoutineDayKey): RoutineDayViewModel

    @Composable
    fun exercise(key: RoutineExerciseKey): PredefinedSetsViewModel

    @Composable
    fun log(key: LogRoutineDayKey): LogRoutineDayViewModel
}

/** The app's ViewModels, scoped to their navigation entry. */
object HiltRoutineViewModels : RoutineViewModels {
    @Composable
    override fun list(): RoutineListViewModel = hiltViewModel()

    @Composable
    override fun routine(key: RoutineKey): RoutineViewModel =
        hiltViewModel<RoutineViewModel, RoutineViewModel.Factory> { it.create(key) }

    @Composable
    override fun day(key: RoutineDayKey): RoutineDayViewModel =
        hiltViewModel<RoutineDayViewModel, RoutineDayViewModel.Factory> { it.create(key) }

    @Composable
    override fun exercise(key: RoutineExerciseKey): PredefinedSetsViewModel =
        hiltViewModel<PredefinedSetsViewModel, PredefinedSetsViewModel.Factory> { it.create(key) }

    @Composable
    override fun log(key: LogRoutineDayKey): LogRoutineDayViewModel =
        hiltViewModel<LogRoutineDayViewModel, LogRoutineDayViewModel.Factory> { it.create(key) }
}

/**
 * The routines' destinations: the routine list, one routine and one day of a routine (RTN-01), the predefined sets of
 * one exercise of a day (RTN-02) and the review of "Log all" (RTN-03). Each carries the day selected on the home
 * screen; [onGoToDay] opens the home screen on a day (an ISO date), as after "Log all".
 */
fun EntryProviderScope<NavKey>.routineEntries(
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    onGoToDay: (String) -> Unit,
    viewModels: RoutineViewModels = HiltRoutineViewModels,
) {
    entry<RoutinesKey> { key -> RoutineListRoute(key, viewModels.list(), onNavigate, onBack) }
    entry<RoutineKey> { key -> RoutineRoute(key, viewModels.routine(key), onNavigate, onBack) }
    entry<RoutineDayKey> { key -> RoutineDayRoute(key, viewModels.day(key), onNavigate, onBack) }
    entry<RoutineExerciseKey> { key -> PredefinedSetsRoute(viewModels.exercise(key), onBack) }
    entry<LogRoutineDayKey> { key -> LogRoutineDayRoute(key, viewModels.log(key), onBack, onGoToDay) }
}

@Composable
fun RoutineListRoute(
    key: RoutinesKey,
    viewModel: RoutineListViewModel,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.openRoutineId) {
        state.openRoutineId?.let {
            viewModel.onRoutineOpened()
            onNavigate(RoutineKey(it, key.date))
        }
    }
    RoutineListScreen(
        state = state,
        actions =
            RoutineListActions(
                onBack = onBack,
                onRoutineClick = { onNavigate(RoutineKey(it, key.date)) },
                onAdd = viewModel::onAddClick,
                onNameChange = viewModel::onNameChange,
                onNotesChange = viewModel::onNotesChange,
                onSave = viewModel::onSave,
                onDismissDraft = viewModel::onDismissDraft,
            ),
    )
}

@Composable
fun RoutineRoute(
    key: RoutineKey,
    viewModel: RoutineViewModel,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isFinished) {
        if (state.isFinished) onBack()
    }
    LaunchedEffect(state.openRoutineId) {
        state.openRoutineId?.let {
            viewModel.onRoutineOpened()
            onNavigate(RoutineKey(it, key.date))
        }
    }
    val naming = rememberCopyNaming()
    RoutineScreen(
        state = state,
        actions =
            RoutineActions(
                onBack = onBack,
                onDayClick = { onNavigate(RoutineDayKey(it, key.date)) },
                onAddDay = viewModel::onAddDayClick,
                onDayNameChange = viewModel::onDayNameChange,
                onSaveDay = viewModel::onSaveDay,
                onDismissDayDraft = viewModel::onDismissDayDraft,
                onReorderDays = viewModel::onReorderDays,
                onMoveDay = viewModel::onMoveDay,
                onEdit = viewModel::onEditClick,
                onNameChange = viewModel::onNameChange,
                onNotesChange = viewModel::onNotesChange,
                onSaveDraft = viewModel::onSaveDraft,
                onDismissDraft = viewModel::onDismissDraft,
                onCopy = { viewModel.onCopy(naming) },
                onCopyFailedShown = viewModel::onCopyFailedShown,
                onDelete = viewModel::onDeleteClick,
                onConfirmDelete = viewModel::onConfirmDelete,
                onDismissDelete = viewModel::onDismissDelete,
            ),
    )
}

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

/** The request name under which the exercise picker hands an exercise to the day [key]. */
internal fun exercisePickRequest(key: RoutineDayKey) = "routine-day-${key.dayId}-exercise"

/** The request name under which the calendar hands the date of a workout to the day [key]. */
internal fun workoutPickRequest(key: RoutineDayKey) = "routine-day-${key.dayId}-workout"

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
