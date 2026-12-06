package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable

/** The messages of copy and move (LOG-08), supersets (LOG-11) and the workout timer (LOG-10), in one snackbar. */
@Composable
internal fun rememberHomeMessages(
    state: HomeUiState,
    transfer: HomeTransferActions,
    supersets: HomeSupersetActions,
    timer: HomeTimerActions,
): SnackbarHostState {
    val snackbar = rememberTransferMessages(state.transfer.message, transfer.onMessageShown)
    SupersetMessages(snackbar, state.supersets.message, supersets.onMessageShown)
    TimerMessages(snackbar, state.timer?.message, timer.onMessageShown)
    return snackbar
}

/** The open dialogs of copy, move and share, supersets, the workout timer and "Remove planned sets", if any. */
@Composable
internal fun HomeDialogs(
    state: HomeUiState,
    transfer: HomeTransferActions,
    supersets: HomeSupersetActions,
    timer: HomeTimerActions,
) {
    TransferDialogs(state.transfer, transfer)
    SupersetDialogs(state.supersets, supersets)
    TimerDialogs(state.timer, timer)
    state.removePlanned?.let { RemovePlannedDialog(it, transfer.planned) }
}
