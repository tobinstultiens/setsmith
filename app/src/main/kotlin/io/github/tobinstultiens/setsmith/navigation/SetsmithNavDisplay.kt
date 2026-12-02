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
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute

/**
 * Root navigation display: owns the back stack and maps each key to its screen.
 *
 * [home] is the content of the start destination; it receives a function that opens another key.
 * [picker] is the content of the exercise picker; its `onChoose` replaces the picker on the back stack with the
 * chosen key, so back from the training screen returns to the screen the picker was opened from.
 * Tests replace [home] and [picker] to run the shell without Hilt.
 */
@Composable
fun SetsmithNavDisplay(
    home: @Composable (onNavigate: (NavKey) -> Unit) -> Unit = { HomeRoute(onNavigate = it) },
    picker: @Composable (key: AddExerciseKey, onChoose: (NavKey) -> Unit, onBack: () -> Unit) -> Unit =
        { key, onChoose, onBack -> ExercisePickerRoute(date = key.date, onExerciseChosen = onChoose, onBack = onBack) },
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
                entry<TrainingKey> { PlaceholderScreen(stringResource(R.string.destination_training), back) }
                entry<AddExerciseKey> { key -> picker(key, replaceTop, back) }
                entry<RoutinesKey> { PlaceholderScreen(stringResource(R.string.destination_routines), back) }
                entry<BodyTrackerKey> { PlaceholderScreen(stringResource(R.string.destination_body_tracker), back) }
                entry<AnalysisKey> { PlaceholderScreen(stringResource(R.string.destination_analysis), back) }
                entry<ToolsKey> { PlaceholderScreen(stringResource(R.string.destination_tools), back) }
                entry<SettingsKey> { PlaceholderScreen(stringResource(R.string.destination_settings), back) }
            },
    )
}
