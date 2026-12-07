package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import io.github.tobinstultiens.setsmith.navigation.ExerciseListMode
import io.github.tobinstultiens.setsmith.navigation.ExerciseOverviewKey
import io.github.tobinstultiens.setsmith.navigation.LogRoutineDayKey
import io.github.tobinstultiens.setsmith.navigation.ManageCategoriesKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import java.time.LocalDate

/**
 * Entry point of the exercise picker: obtains the ViewModel and turns the choice of an exercise into the
 * training key for [date]. Back steps up inside the picker first and leaves it from the category list.
 * [onNavigate] opens category management, the exercise editor and an exercise's overview on top of the picker.
 * In [ExerciseListMode.MANAGE] (the drawer's "Exercises") a tap opens the exercise's editor and the training
 * key is never built, so nothing can be added to a day. Only when adding to a day can the picker list a routine's
 * days instead of all exercises (GAP-06): the caller gives a [routineViewModel] only in that mode, and its "Log all"
 * opens the review for [date].
 */
@Composable
fun ExercisePickerRoute(
    date: String,
    onExerciseChosen: (NavKey) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    mode: ExerciseListMode = ExerciseListMode.ADD_TO_DAY,
    viewModel: ExercisePickerViewModel = pickerViewModel(ExerciseFilter()),
    routineViewModel: PickerRoutineViewModel? = null,
) {
    ExercisePickerRoute(
        onExercisePicked = { exerciseId ->
            when (mode) {
                ExerciseListMode.ADD_TO_DAY -> onExerciseChosen(TrainingKey(exerciseId, date))
                ExerciseListMode.MANAGE -> onNavigate(ExerciseEditorKey(exerciseId = exerciseId))
            }
        },
        onNavigate = onNavigate,
        onBack = onBack,
        isManaging = mode == ExerciseListMode.MANAGE,
        viewModel = viewModel,
        routineViewModel = routineViewModel,
        onOpenLog = { dayId -> onNavigate(LogRoutineDayKey(dayId, date)) },
    )
}

/**
 * The exercise picker in "choose and return" mode: search, the category list, "New exercise" and "Edit exercise"
 * work as when logging, and the chosen exercise's id goes to [onExercisePicked] (a routine day adds it, the home
 * screen replaces an exercise with it). Only the exercises [filter] accepts are listed. With a [routineViewModel]
 * the title chooses between all exercises and a routine's days (GAP-06); a tap on one of its exercises is the same
 * choice as in the list and "Log all" of a day calls [onOpenLog] once the question before it, if any, was answered.
 */
@Composable
fun ExercisePickerRoute(
    onExercisePicked: (exerciseId: Long) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    filter: ExerciseFilter = ExerciseFilter(),
    isManaging: Boolean = false,
    viewModel: ExercisePickerViewModel = pickerViewModel(filter),
    routineViewModel: PickerRoutineViewModel? = null,
    onOpenLog: (dayId: Long) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val routine = routineViewModel?.let { routineView(it, state.query, onOpenLog) }
    // With a routine listed, back steps up only out of a search; the category list below is not shown.
    val canStepBack = if (routine?.state?.routineId != null) state.query.isNotEmpty() else state.canStepBack
    BackHandler(enabled = canStepBack, onBack = viewModel::onStepBack)
    ExercisePickerScreen(
        state = state,
        isManaging = isManaging,
        routine = routine,
        onBackClick = { if (canStepBack) viewModel.onStepBack() else onBack() },
        onQueryChange = viewModel::onQueryChange,
        onCategoryClick = viewModel::onCategoryClick,
        onExerciseClick = onExercisePicked,
        onEditCategoriesClick = { onNavigate(ManageCategoriesKey) },
        onNewExerciseClick = {
            onNavigate(ExerciseEditorKey(categoryId = state.category?.id ?: ExerciseEditorKey.NO_CATEGORY))
        },
        onEditExerciseClick = { exerciseId -> onNavigate(ExerciseEditorKey(exerciseId = exerciseId)) },
        onFavouriteChange = viewModel::onFavouriteChange,
        onViewHistoryClick = { exerciseId -> onNavigate(ExerciseOverviewKey(exerciseId)) },
        onShowUsageChange = viewModel::onShowUsageChange,
        onEquipmentClick = viewModel::onEquipmentClick,
    )
}

/**
 * The routine view of the picker: the search text goes to [viewModel], and once it says the review of a day is to
 * open, [onOpenLog] is called once.
 */
@Composable
private fun routineView(
    viewModel: PickerRoutineViewModel,
    query: String,
    onOpenLog: (dayId: Long) -> Unit,
): PickerRoutine {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(query) { viewModel.onQueryChange(query) }
    LaunchedEffect(state.openLogDayId) {
        state.openLogDayId?.let {
            viewModel.onLogOpened()
            onOpenLog(it)
        }
    }
    return PickerRoutine(
        state,
        PickerRoutineActions(
            onChoose = viewModel::onRoutineChosen,
            onLogAll = viewModel::onLogAllClick,
            onConfirmLog = viewModel::onConfirmLog,
            onDismissLogWarning = viewModel::onDismissLogWarning,
        ),
    )
}

/** The picker's routine ViewModel of this navigation entry, adding to the workout of [date] (an ISO date). */
@Composable
fun hiltPickerRoutineViewModel(date: String): PickerRoutineViewModel =
    hiltViewModel<PickerRoutineViewModel, PickerRoutineViewModel.Factory>(
        creationCallback = { factory -> factory.create(LocalDate.parse(date)) },
    )

/** The picker's ViewModel of this navigation entry, listing what [filter] accepts. */
@Composable
private fun pickerViewModel(filter: ExerciseFilter): ExercisePickerViewModel =
    hiltViewModel<ExercisePickerViewModel, ExercisePickerViewModel.Factory>(
        creationCallback = { factory -> factory.create(filter) },
    )
