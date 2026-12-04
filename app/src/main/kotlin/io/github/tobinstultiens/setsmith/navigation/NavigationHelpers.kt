package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.shared.RecordHistoryViewModel

/** Opens a key on top of the stack; the home screen on a date is "Go to day" instead ([goToDay]). */
internal fun navigateOn(
    backStack: MutableList<NavKey>,
    goToDay: (String) -> Unit,
): (NavKey) -> Unit =
    { key ->
        val date = (key as? HomeKey)?.date
        if (date != null) goToDay(date) else backStack.add(key)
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
