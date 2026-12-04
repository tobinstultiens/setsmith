package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.tobinstultiens.setsmith.feature.body.BodyTrackerViewModels
import io.github.tobinstultiens.setsmith.feature.body.HiltBodyTrackerViewModels
import io.github.tobinstultiens.setsmith.feature.body.bodyTrackerEntries
import io.github.tobinstultiens.setsmith.feature.data.BackupRoute
import io.github.tobinstultiens.setsmith.feature.data.export.ExportRoute
import io.github.tobinstultiens.setsmith.feature.data.history.DeleteHistoryRoute
import io.github.tobinstultiens.setsmith.feature.exercises.CategoryViewModels
import io.github.tobinstultiens.setsmith.feature.exercises.ExerciseViewModels
import io.github.tobinstultiens.setsmith.feature.exercises.HiltCategoryViewModels
import io.github.tobinstultiens.setsmith.feature.exercises.HiltExerciseViewModels
import io.github.tobinstultiens.setsmith.feature.exercises.categoryEntries
import io.github.tobinstultiens.setsmith.feature.exercises.exerciseEntries
import io.github.tobinstultiens.setsmith.feature.log.copy.CopyWorkoutRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.training.ExerciseOverviewRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.feature.progress.analysis.AnalysisRoute
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarRoute
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsRoute
import io.github.tobinstultiens.setsmith.feature.progress.records.RecordsRoute
import io.github.tobinstultiens.setsmith.feature.progress.statistics.StatisticsRoute
import io.github.tobinstultiens.setsmith.feature.routines.HiltRoutineViewModels
import io.github.tobinstultiens.setsmith.feature.routines.RoutineViewModels
import io.github.tobinstultiens.setsmith.feature.routines.routineEntries
import io.github.tobinstultiens.setsmith.feature.settings.SettingsRoute
import io.github.tobinstultiens.setsmith.feature.tools.OneRepMaxCalculatorRoute
import io.github.tobinstultiens.setsmith.feature.tools.PlateCalculatorRoute
import io.github.tobinstultiens.setsmith.feature.tools.PlatesRoute
import io.github.tobinstultiens.setsmith.feature.tools.SetCalculatorRoute
import io.github.tobinstultiens.setsmith.feature.tools.ToolsScreen
import io.github.tobinstultiens.setsmith.shared.RecordHistoryViewModel

/**
 * Root navigation display: owns the back stack and maps each key to its screen.
 *
 * [home] is the content of the start destination; it receives its key (which may carry a date to show) and a
 * function that opens another key.
 * [calendar] is the content of the calendar: with a picker key it hands a tapped date to `onPicked`, which stores it
 * in [DatePickResults] and goes back; otherwise its `onGoToDay` replaces the back stack with the home screen on that
 * date.
 * [settings] is the content of the settings screen.
 * [exerciseOverview] is the content of the exercise overview (History, Graph, records, statistics, notes of one
 * exercise outside a workout), opened from the exercise picker's menu and from the calendar's day panel (its
 * `onOpenExercise`); its `onGoToDay` opens the home screen on a day of the history. It adds nothing to any day.
 * [picker] is the content of the exercise picker; its `onChoose` replaces the picker on the back stack with the
 * chosen key, so back from the training screen returns to the screen the picker was opened from, and its
 * `onNavigate` opens a key on top of the picker (category management, the exercise editor), so back returns to the
 * picker.
 * [bodyTracker] supplies the ViewModels of the body tracker's screens.
 * [training] is the content of the training screen of one exercise on one day; it can open another key (the history
 * opens a set on its own day).
 * [trainingViewModel] supplies the ViewModel of the real training screen, [recordHistoryViewModel] the one of its
 * record history panel.
 * [backup] is the content of the backup and restore screen; its "Export to CSV" row opens the export screen.
 * [categories] supplies the ViewModels of category management.
 * [records] is the content of the records screen of one weight-and-reps exercise (PRG-02); its record history's
 * "Go to day" is its `onGoToDay`, and so is the statistics screen's.
 * Opening a [HomeKey] with a date through any `onNavigate` is "Go to day" as well (the training screen's record history
 * and graph use it): the back stack is replaced by the home screen on that date, as for every `onGoToDay`.
 * [export] is the content of the CSV export screen.
 * [exercises] supplies the ViewModels of exercise management.
 * [exercisePicker] is the content of the exercise picker in pick mode: its `onPicked` stores the chosen exercise in
 * [ExercisePickResults] under the key's request name and goes back.
 * [routines] supplies the ViewModels of the routine screens.
 * [oneRepMaxCalculator] and [setCalculator] are the content of the two calculators of one exercise (TLS-02).
 * [plateCalculator] is the content of the plate calculator (TLS-03), opened from the training screen or from the Tools
 * screen of the home menu; it opens the plate list, whose content is [plates] (also opened from Settings).
 * [statistics] is the content of the statistics screen of one exercise (PRG-04).
 * [deleteHistory] is the content of the screen that deletes workout history in bulk (DAT-04); it opens the calendar
 * and the exercise picker in pick mode and the backup screen.
 * [copyWorkout] is the content of the screen that copies sets of another day to the selected one (LOG-08).
 * [analysis] is the content of the analysis screen (PRG-06), opened from the menu of the home screen.
 * [goals] is the content of the exercise goals (PRG-07), opened from the menu of the home screen; it opens the
 * exercise picker in pick mode and opens a day on the home screen through its `onGoToDay`.
 * [openDay] asks to open the home screen on a day (the workout timer notification's tap opens today, LOG-10); each
 * request number is applied once, also across recreation.
 * Tests replace [home], [picker], [exerciseOverview], [training], [bodyTracker], [backup], [categories], [export], [exercises],
 * [calendar], [settings], [exercisePicker], [routines], [records], [oneRepMaxCalculator], [setCalculator], [statistics],
 * [deleteHistory], [copyWorkout], [analysis], [goals], [plateCalculator] and [plates] to run the shell without Hilt.
 */
@Composable
fun SetsmithNavDisplay(
    home: @Composable (key: HomeKey, onNavigate: (NavKey) -> Unit) -> Unit =
        { key, onNavigate -> HomeRoute(key = key, onNavigate = onNavigate) },
    picker: @Composable (
        key: AddExerciseKey,
        onChoose: (NavKey) -> Unit,
        onBack: () -> Unit,
        onNavigate: (NavKey) -> Unit,
    ) -> Unit =
        { key, onChoose, onBack, onNavigate ->
            ExercisePickerRoute(date = key.date, onExerciseChosen = onChoose, onNavigate = onNavigate, onBack = onBack)
        },
    bodyTracker: BodyTrackerViewModels = HiltBodyTrackerViewModels,
    trainingViewModel: @Composable (key: TrainingKey) -> TrainingViewModel = { key ->
        hiltViewModel<TrainingViewModel, TrainingViewModel.Factory>(creationCallback = { it.create(key) })
    },
    recordHistoryViewModel: @Composable (key: TrainingKey) -> RecordHistoryViewModel = { hiltRecordHistory(it) },
    training: @Composable (key: TrainingKey, onBack: () -> Unit, onNavigate: (NavKey) -> Unit) -> Unit =
        { key, onBack, onNavigate ->
            TrainingDestination(key, onBack, onNavigate, trainingViewModel(key)) { recordHistoryViewModel(key) }
        },
    backup: @Composable (onBack: () -> Unit, onNavigate: (NavKey) -> Unit) -> Unit =
        { onBack, onNavigate -> BackupRoute(onBack = onBack, onExportClick = { onNavigate(ExportKey) }) },
    categories: CategoryViewModels = HiltCategoryViewModels,
    export: @Composable (onBack: () -> Unit) -> Unit = { ExportRoute(onBack = it) },
    exercises: ExerciseViewModels = HiltExerciseViewModels,
    calendar: @Composable (
        key: CalendarKey,
        onGoToDay: (String) -> Unit,
        onPicked: (String) -> Unit,
        onOpenExercise: (Long) -> Unit,
        onBack: () -> Unit,
    ) -> Unit =
        { key, onGoToDay, onPicked, onOpenExercise, onBack ->
            CalendarRoute(
                key = key,
                onGoToDay = onGoToDay,
                onDatePicked = onPicked,
                onOpenExercise = onOpenExercise,
                onBack = onBack,
            )
        },
    exerciseOverview: @Composable (
        key: ExerciseOverviewKey,
        onBack: () -> Unit,
        onNavigate: (NavKey) -> Unit,
        onGoToDay: (String) -> Unit,
    ) -> Unit =
        { key, onBack, onNavigate, onGoToDay ->
            ExerciseOverviewRoute(key = key, onBack = onBack, onNavigate = onNavigate, onGoToDay = onGoToDay)
        },
    settings: @Composable (onNavigate: (NavKey) -> Unit, onBack: () -> Unit) -> Unit =
        { onNavigate, onBack -> SettingsRoute(onNavigate = onNavigate, onBack = onBack) },
    exercisePicker: @Composable (
        key: PickExerciseKey,
        onPicked: (Long) -> Unit,
        onBack: () -> Unit,
        onNavigate: (NavKey) -> Unit,
    ) -> Unit =
        { key, onPicked, onBack, onNavigate ->
            ExercisePickerRoute(
                onExercisePicked = onPicked,
                onNavigate = onNavigate,
                onBack = onBack,
                filter = key.filter,
            )
        },
    routines: RoutineViewModels = HiltRoutineViewModels,
    records: @Composable (
        key: RecordsKey,
        onGoToDay: (String) -> Unit,
        onNavigate: (NavKey) -> Unit,
        onBack: () -> Unit,
    ) -> Unit =
        { key, onGoToDay, onNavigate, onBack ->
            RecordsRoute(key = key, onGoToDay = onGoToDay, onNavigate = onNavigate, onBack = onBack)
        },
    oneRepMaxCalculator: @Composable (key: OneRepMaxCalculatorKey, onBack: () -> Unit) -> Unit =
        { key, onBack -> OneRepMaxCalculatorRoute(key = key, onBack = onBack) },
    setCalculator: @Composable (key: SetCalculatorKey, onBack: () -> Unit) -> Unit =
        { key, onBack -> SetCalculatorRoute(key = key, onBack = onBack) },
    plateCalculator: @Composable (key: PlateCalculatorKey, onBack: () -> Unit, onNavigate: (NavKey) -> Unit) -> Unit =
        { key, onBack, onNavigate -> PlateCalculatorRoute(key = key, onBack = onBack, onNavigate = onNavigate) },
    plates: @Composable (key: PlatesKey, onBack: () -> Unit) -> Unit =
        { key, onBack -> PlatesRoute(key = key, onBack = onBack) },
    statistics: @Composable (key: StatisticsKey, onGoToDay: (String) -> Unit, onBack: () -> Unit) -> Unit =
        { key, onGoToDay, onBack -> StatisticsRoute(key = key, onGoToDay = onGoToDay, onBack = onBack) },
    deleteHistory: @Composable (onNavigate: (NavKey) -> Unit, onBack: () -> Unit) -> Unit =
        { onNavigate, onBack -> DeleteHistoryRoute(onNavigate = onNavigate, onBack = onBack) },
    copyWorkout: @Composable (key: CopyWorkoutKey, onBack: () -> Unit) -> Unit =
        { key, onBack -> CopyWorkoutRoute(key = key, onBack = onBack) },
    analysis: @Composable (onBack: () -> Unit) -> Unit = { AnalysisRoute(onBack = it) },
    goals: @Composable (onNavigate: (NavKey) -> Unit, onGoToDay: (String) -> Unit, onBack: () -> Unit) -> Unit =
        { onNavigate, onGoToDay, onBack ->
            GoalsRoute(onNavigate = onNavigate, onGoToDay = onGoToDay, onBack = onBack)
        },
    openDay: DayRequest? = null,
) {
    val backStack = rememberNavBackStack(HomeKey())
    val goToDay = goToDayOn(backStack)
    // The home screen is the root: opening it on a date from anywhere (a record history, a graph point) is "Go to day".
    val navigate = navigateOn(backStack, goToDay)
    val back: () -> Unit = { backStack.removeLastOrNull() }
    val replaceTop: (NavKey) -> Unit = {
        backStack.removeLastOrNull()
        backStack.add(it)
    }
    val pickResults = rememberDatePickResults()
    val exercisePickResults = rememberExercisePickResults()
    OpenDayEffect(openDay, goToDay)
    CompositionLocalProvider(
        LocalDatePickResults provides pickResults,
        LocalExercisePickResults provides exercisePickResults,
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = back,
            entryDecorators =
                listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
            entryProvider =
                entryProvider {
                    entry<HomeKey> { key -> home(key, navigate) }
                    entry<CalendarKey> { key ->
                        calendar(
                            key,
                            goToDay,
                            { date ->
                                key.pickRequest?.let { pickResults.post(it, date) }
                                back()
                            },
                            { exerciseId -> navigate(ExerciseOverviewKey(exerciseId)) },
                            back,
                        )
                    }
                    entry<ExerciseOverviewKey> { key -> exerciseOverview(key, back, navigate, goToDay) }
                    entry<TrainingKey> { key -> training(key, back, trainingNavigation(key, navigate, replaceTop)) }
                    entry<CopyWorkoutKey> { key -> copyWorkout(key, back) }
                    progressEntries(records, statistics, goToDay, navigate, back)
                    calculatorEntries(oneRepMaxCalculator, setCalculator, back)
                    plateEntries(plateCalculator, plates, navigate, back)
                    entry<AddExerciseKey> { key -> picker(key, replaceTop, back, navigate) }
                    exercisePickEntry(exercisePickResults, exercisePicker, back, navigate)
                    categoryEntries(onNavigate = navigate, onBack = back, viewModels = categories)
                    exerciseEntries(onBack = back, viewModels = exercises)
                    routineEntries(onNavigate = navigate, onBack = back, onGoToDay = goToDay, viewModels = routines)
                    bodyTrackerEntries(onNavigate = navigate, onBack = back, viewModels = bodyTracker)
                    entry<AnalysisKey> { analysis(back) }
                    entry<GoalsKey> { goals(navigate, goToDay, back) }
                    entry<SettingsKey> { settings(navigate, back) }
                    dataEntries(backup, export, deleteHistory, navigate, back)
                },
        )
    }
}

/**
 * Opens the home screen on a date and drops everything above it; a new request number makes a new home screen that
 * starts on the date even when the one it replaces was opened on the same date.
 */
private fun goToDayOn(backStack: MutableList<NavKey>): (String) -> Unit =
    { date ->
        val request = backStack.filterIsInstance<HomeKey>().firstOrNull()?.request ?: 0
        backStack.clear()
        backStack.add(HomeKey(date = date, request = request + 1))
    }

/** Opens the home screen on the day [request] names, once per request number (also across recreation). */
@Composable
private fun OpenDayEffect(
    request: DayRequest?,
    goToDay: (String) -> Unit,
) {
    var applied by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(request) {
        if (request != null && request.number > applied) {
            applied = request.number
            goToDay(request.date)
        }
    }
}

/** The exercise picker in pick mode: stores the chosen exercise in [results] under the key's request and goes back. */
private fun EntryProviderScope<NavKey>.exercisePickEntry(
    results: ExercisePickResults,
    content: @Composable (PickExerciseKey, (Long) -> Unit, () -> Unit, (NavKey) -> Unit) -> Unit,
    onBack: () -> Unit,
    onNavigate: (NavKey) -> Unit,
) {
    entry<PickExerciseKey> { key ->
        val onPicked: (Long) -> Unit = { exerciseId ->
            results.post(key.pickRequest, exerciseId.toString())
            onBack()
        }
        content(key, onPicked, onBack, onNavigate)
    }
}

/** The records (PRG-02) and the statistics (PRG-04) of one exercise. */
private fun EntryProviderScope<NavKey>.progressEntries(
    records: @Composable (RecordsKey, (String) -> Unit, (NavKey) -> Unit, () -> Unit) -> Unit,
    statistics: @Composable (StatisticsKey, (String) -> Unit, () -> Unit) -> Unit,
    onGoToDay: (String) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    entry<RecordsKey> { key -> records(key, onGoToDay, onNavigate, onBack) }
    entry<StatisticsKey> { key -> statistics(key, onGoToDay, onBack) }
}

/** The two calculators of one exercise (TLS-02). */
private fun EntryProviderScope<NavKey>.calculatorEntries(
    oneRepMaxCalculator: @Composable (OneRepMaxCalculatorKey, () -> Unit) -> Unit,
    setCalculator: @Composable (SetCalculatorKey, () -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    entry<OneRepMaxCalculatorKey> { key -> oneRepMaxCalculator(key, onBack) }
    entry<SetCalculatorKey> { key -> setCalculator(key, onBack) }
}

/**
 * The plate calculator and the plate list (TLS-03), and the Tools screen of the home menu, which lists them as the
 * tools that work without an exercise.
 */
private fun EntryProviderScope<NavKey>.plateEntries(
    plateCalculator: @Composable (PlateCalculatorKey, () -> Unit, (NavKey) -> Unit) -> Unit,
    plates: @Composable (PlatesKey, () -> Unit) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    entry<ToolsKey> {
        ToolsScreen(
            onBackClick = onBack,
            onPlateCalculatorClick = { onNavigate(PlateCalculatorKey()) },
            onPlatesClick = { onNavigate(PlatesKey()) },
        )
    }
    entry<PlateCalculatorKey> { key -> plateCalculator(key, onBack, onNavigate) }
    entry<PlatesKey> { key -> plates(key, onBack) }
}

/** The data screens reached from Settings: backup and restore (DAT-01), export (DAT-03), delete history (DAT-04). */
private fun EntryProviderScope<NavKey>.dataEntries(
    backup: @Composable (() -> Unit, (NavKey) -> Unit) -> Unit,
    export: @Composable (() -> Unit) -> Unit,
    deleteHistory: @Composable ((NavKey) -> Unit, () -> Unit) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    entry<BackupKey> { backup(onBack, onNavigate) }
    entry<ExportKey> { export(onBack) }
    entry<DeleteHistoryKey> { deleteHistory(onNavigate, onBack) }
}

/**
 * Where the training screen of [current] goes: another exercise of the same day (the "Exercises" panel, "Go" on the
 * next-exercise question, a superset jump of LOG-11) replaces it, so Back leaves training in one step however often
 * the user switched; everything else (a set of another day from the history, the records, the calculators) is
 * pushed on top.
 */
internal fun trainingNavigation(
    current: TrainingKey,
    navigate: (NavKey) -> Unit,
    replaceTop: (NavKey) -> Unit,
): (NavKey) -> Unit =
    { next ->
        val switchesExercise = next is TrainingKey && next.date == current.date && next.selectedSetId == null
        if (switchesExercise) replaceTop(next) else navigate(next)
    }
