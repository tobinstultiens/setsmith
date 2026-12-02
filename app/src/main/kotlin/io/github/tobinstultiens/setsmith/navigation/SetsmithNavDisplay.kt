package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.feature.body.BodyTrackerViewModels
import io.github.tobinstultiens.setsmith.feature.body.HiltBodyTrackerViewModels
import io.github.tobinstultiens.setsmith.feature.body.bodyTrackerEntries
import io.github.tobinstultiens.setsmith.feature.data.BackupRoute
import io.github.tobinstultiens.setsmith.feature.data.export.ExportRoute
import io.github.tobinstultiens.setsmith.feature.exercises.CategoryViewModels
import io.github.tobinstultiens.setsmith.feature.exercises.ExerciseViewModels
import io.github.tobinstultiens.setsmith.feature.exercises.HiltCategoryViewModels
import io.github.tobinstultiens.setsmith.feature.exercises.HiltExerciseViewModels
import io.github.tobinstultiens.setsmith.feature.exercises.categoryEntries
import io.github.tobinstultiens.setsmith.feature.exercises.exerciseEntries
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.settings.SettingsRoute

/**
 * Root navigation display: owns the back stack and maps each key to its screen.
 *
 * [home] is the content of the start destination; it receives a function that opens another key.
 * [picker] is the content of the exercise picker; its `onChoose` replaces the picker on the back stack with the
 * chosen key, so back from the training screen returns to the screen the picker was opened from, and its
 * `onNavigate` opens a key on top of the picker (category management, the exercise editor), so back returns to the
 * picker.
 * [bodyTracker] supplies the ViewModels of the body tracker's screens.
 * [training] is the content of the training screen of one exercise on one day; it can open another key (the history
 * opens a set on its own day).
 * [backup] is the content of the backup and restore screen.
 * [categories] supplies the ViewModels of category management.
 * [export] is the content of the CSV export screen.
 * [exercises] supplies the ViewModels of exercise management.
 * Tests replace [home], [picker], [training], [bodyTracker], [backup], [categories], [export] and [exercises] to run
 * the shell without Hilt.
 */
@Composable
fun SetsmithNavDisplay(
    home: @Composable (onNavigate: (NavKey) -> Unit) -> Unit = { HomeRoute(onNavigate = it) },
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
    training: @Composable (key: TrainingKey, onBack: () -> Unit, onNavigate: (NavKey) -> Unit) -> Unit =
        { key, onBack, onNavigate -> TrainingRoute(key = key, onBack = onBack, onNavigate = onNavigate) },
    backup: @Composable (onBack: () -> Unit) -> Unit = { BackupRoute(onBack = it) },
    categories: CategoryViewModels = HiltCategoryViewModels,
    export: @Composable (onBack: () -> Unit) -> Unit = { ExportRoute(onBack = it) },
    exercises: ExerciseViewModels = HiltExerciseViewModels,
) {
    val backStack = rememberNavBackStack(HomeKey)
    val navigate: (NavKey) -> Unit = { backStack.add(it) }
    val back: () -> Unit = { backStack.removeLastOrNull() }
    val replaceTop: (NavKey) -> Unit = {
        backStack.removeLastOrNull()
        backStack.add(it)
    }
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
                entry<HomeKey> { home(navigate) }
                entry<CalendarKey> { PlaceholderScreen(stringResource(R.string.destination_calendar), back) }
                entry<TrainingKey> { key -> training(key, back, navigate) }
                entry<AddExerciseKey> { key -> picker(key, replaceTop, back, navigate) }
                categoryEntries(onNavigate = navigate, onBack = back, viewModels = categories)
                exerciseEntries(onBack = back, viewModels = exercises)
                entry<RoutinesKey> { PlaceholderScreen(stringResource(R.string.destination_routines), back) }
                bodyTrackerEntries(onNavigate = navigate, onBack = back, viewModels = bodyTracker)
                entry<AnalysisKey> { PlaceholderScreen(stringResource(R.string.destination_analysis), back) }
                entry<ToolsKey> { PlaceholderScreen(stringResource(R.string.destination_tools), back) }
                entry<SettingsKey> { SettingsRoute(onNavigate = navigate, onBack = back) }
                entry<BackupKey> { backup(back) }
                entry<ExportKey> { export(back) }
            },
    )
}
