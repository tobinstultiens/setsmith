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

/**
 * Root navigation display: owns the back stack and maps each key to its screen.
 *
 * [home] is the content of the start destination; it receives a function that opens another key.
 * Tests replace it to run the shell without Hilt.
 */
@Composable
fun SetsmithNavDisplay(home: @Composable (onNavigate: (NavKey) -> Unit) -> Unit = { HomeRoute(onNavigate = it) }) {
    val backStack = rememberNavBackStack(HomeKey)
    val navigate: (NavKey) -> Unit = { backStack.add(it) }
    val back: () -> Unit = { backStack.removeLastOrNull() }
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
                entry<AddExerciseKey> { PlaceholderScreen(stringResource(R.string.destination_add_exercise), back) }
                entry<RoutinesKey> { PlaceholderScreen(stringResource(R.string.destination_routines), back) }
                entry<BodyTrackerKey> { PlaceholderScreen(stringResource(R.string.destination_body_tracker), back) }
                entry<AnalysisKey> { PlaceholderScreen(stringResource(R.string.destination_analysis), back) }
                entry<ToolsKey> { PlaceholderScreen(stringResource(R.string.destination_tools), back) }
                entry<SettingsKey> { PlaceholderScreen(stringResource(R.string.destination_settings), back) }
            },
    )
}
