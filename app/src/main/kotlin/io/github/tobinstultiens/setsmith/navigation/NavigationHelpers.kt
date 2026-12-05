package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.shared.RecordHistoryViewModel

/** Opens a key on top of the stack; the home screen on a date is "Go to day" instead ([goToHome]). */
internal fun navigateOn(
    backStack: MutableList<NavKey>,
    goToHome: (HomeKey) -> Unit = goToHomeOn(backStack),
): (NavKey) -> Unit =
    { key ->
        if (key is HomeKey && key.date != null) goToHome(key) else backStack.add(key)
    }

/** Opens the home screen on [date] ("Go to day"): [goToHomeOn] with nothing selected. */
internal fun goToDayOn(backStack: MutableList<NavKey>): (String) -> Unit {
    val goToHome = goToHomeOn(backStack)
    return { date -> goToHome(HomeKey(date = date)) }
}

/**
 * Opens the home screen as [home] says (its date, and the exercise to select) and drops everything above it; a new
 * request number makes a new home screen that starts on the date even when the one it replaces was opened on the same
 * date. The back stack holds one home screen afterwards.
 */
internal fun goToHomeOn(backStack: MutableList<NavKey>): (HomeKey) -> Unit =
    { home ->
        val request = backStack.filterIsInstance<HomeKey>().firstOrNull()?.request ?: 0
        backStack.clear()
        backStack.add(home.copy(request = request + 1))
    }

/**
 * Closes the screen on top, but never the last one: an empty stack crashes `NavDisplay` ("backstack cannot be
 * empty"). The guard is needed because the back handler of `NavDisplay` is enabled from the stack of the last
 * composition: two Back presses that arrive before the first pop was composed (`input keyevent 4 4`, a quick double
 * press) both reach this function, and the second would remove the home screen (#151). The home screen stays; the
 * system leaves the app from there on the next press.
 */
internal fun popOnTop(backStack: MutableList<NavKey>) {
    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
}

@Composable
internal fun hiltRecordHistory(key: TrainingKey) =
    hiltViewModel<RecordHistoryViewModel, RecordHistoryViewModel.Factory>(
        creationCallback = { it.create(key.exerciseId) },
    )

/** The real training screen with the ViewModels the shell supplies. */
@Composable
internal fun TrainingDestination(
    key: TrainingKey,
    onBack: () -> Unit,
    onNavigate: (NavKey) -> Unit,
    viewModel: TrainingViewModel,
    recordHistoryViewModel: @Composable () -> RecordHistoryViewModel,
) = TrainingRoute(
    key = key,
    onBack = onBack,
    onNavigate = onNavigate,
    viewModel = viewModel,
    recordHistoryViewModel = recordHistoryViewModel,
)
