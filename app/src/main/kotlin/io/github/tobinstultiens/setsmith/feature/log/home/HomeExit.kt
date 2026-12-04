package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog

/**
 * "Confirm before exit" (SET-01): while [enabled], Back on the home screen asks first and calls [onExit] only when
 * the user confirms. While it is off the handler is not registered and Back leaves as it always did. Call it before
 * the screen's own handlers so that closing selection mode still comes first.
 */
@Composable
internal fun ConfirmExitHandler(
    enabled: Boolean,
    onExit: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = enabled) { asking = true }
    if (asking && enabled) {
        ConfirmationDialog(
            title = stringResource(R.string.home_exit_title),
            message = stringResource(R.string.home_exit_message),
            confirmLabel = stringResource(R.string.home_exit_confirm),
            dismissLabel = stringResource(R.string.home_exit_stay),
            onConfirm = {
                asking = false
                onExit()
            },
            onDismiss = { asking = false },
        )
    }
}
