package io.github.tobinstultiens.setsmith.feature.log.move

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.LocalDatePickResults
import io.github.tobinstultiens.setsmith.navigation.MoveRequest
import io.github.tobinstultiens.setsmith.navigation.MoveWorkoutKey

/** The request name under which the calendar returns the date the review's sets move to. */
internal const val MOVE_DATE_REQUEST = "move-review-date"

/**
 * Entry point of the review of "Move workout" (GAP-02): obtains the ViewModel for [key]. "Choose date" opens the
 * calendar in pick mode, the same date choice the move of a whole workout always used; the date picked there goes to
 * the ViewModel, and the move it asks for is handed to [onMove], which closes the review and lets the home screen
 * carry it out. Back from the calendar returns here with the ticks as they were.
 */
@Composable
fun MoveWorkoutRoute(
    key: MoveWorkoutKey,
    onBack: () -> Unit,
    onNavigate: (NavKey) -> Unit,
    onMove: (MoveRequest) -> Unit,
    viewModel: MoveWorkoutViewModel =
        hiltViewModel<MoveWorkoutViewModel, MoveWorkoutViewModel.Factory>(creationCallback = { it.create(key) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val datePicks = LocalDatePickResults.current
    val picked = datePicks.peek(MOVE_DATE_REQUEST)
    LaunchedEffect(picked) {
        if (picked != null) {
            viewModel.onDatePicked(picked)
            datePicks.consume(MOVE_DATE_REQUEST)
        }
    }
    val currentOnMove by rememberUpdatedState(onMove)
    LaunchedEffect(state.request) {
        state.request?.let { request ->
            viewModel.onRequestShown()
            currentOnMove(request)
        }
    }
    MoveWorkoutScreen(
        state = state,
        actions =
            MoveWorkoutActions(
                onBack = onBack,
                onSetTickChange = viewModel::onSetTickChange,
                onExerciseTickToggle = viewModel::onExerciseTickToggle,
                onChooseDateClick = {
                    if (state.canChooseDate) onNavigate(CalendarKey(pickRequest = MOVE_DATE_REQUEST, date = key.date))
                },
            ),
    )
}
