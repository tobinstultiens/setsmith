package io.github.tobinstultiens.setsmith.feature.data.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.BackupKey
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.LocalDatePickResults
import io.github.tobinstultiens.setsmith.navigation.LocalExercisePickResults
import io.github.tobinstultiens.setsmith.navigation.PickExerciseKey

/** The request names under which the calendar and the exercise picker hand their choice to this screen. */
internal const val START_PICK_REQUEST = "delete-history-start"
internal const val END_PICK_REQUEST = "delete-history-end"
internal const val EXERCISE_PICK_REQUEST = "delete-history-exercise"

/**
 * Entry point of the delete history screen (DAT-04): obtains the ViewModel, opens the calendar and the exercise
 * picker in their pick modes and takes what they hand back once, and opens the backup screen by its key.
 */
@Composable
fun DeleteHistoryRoute(
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    viewModel: DeleteHistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val datePicks = LocalDatePickResults.current
    val pickedStart = datePicks.peek(START_PICK_REQUEST)
    LaunchedEffect(pickedStart) {
        if (pickedStart != null) {
            viewModel.onRangeStartPicked(pickedStart)
            datePicks.consume(START_PICK_REQUEST)
        }
    }
    val pickedEnd = datePicks.peek(END_PICK_REQUEST)
    LaunchedEffect(pickedEnd) {
        if (pickedEnd != null) {
            viewModel.onRangeEndPicked(pickedEnd)
            datePicks.consume(END_PICK_REQUEST)
        }
    }
    val exercisePicks = LocalExercisePickResults.current
    val pickedExercise = exercisePicks.peek(EXERCISE_PICK_REQUEST)
    LaunchedEffect(pickedExercise) {
        if (pickedExercise != null) {
            viewModel.onExercisePicked(pickedExercise)
            exercisePicks.consume(EXERCISE_PICK_REQUEST)
        }
    }

    DeleteHistoryScreen(
        state = state,
        actions =
            DeleteHistoryActions(
                onBack = onBack,
                onChoiceSelected = viewModel::onChoiceSelected,
                onPickStart = {
                    onNavigate(CalendarKey(pickRequest = START_PICK_REQUEST, date = state.rangeStart?.toString()))
                },
                onPickEnd = {
                    val shown = state.rangeEnd ?: state.rangeStart
                    onNavigate(CalendarKey(pickRequest = END_PICK_REQUEST, date = shown?.toString()))
                },
                onPickExercise = { onNavigate(PickExerciseKey(pickRequest = EXERCISE_PICK_REQUEST)) },
                onBackupClick = { onNavigate(BackupKey) },
                onDeleteClick = viewModel::onDeleteClick,
                onTypedWordChange = viewModel::onTypedWordChange,
                onConfirmDelete = viewModel::onConfirmDelete,
                onDismissConfirmation = viewModel::onDismissConfirmation,
            ),
    )
}
