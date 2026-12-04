package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import kotlinx.coroutines.flow.filter

/**
 * Shows the "New personal record" notice as a snackbar when [show] turns true. The ViewModel is told as soon as
 * it is on screen, so the state is cleared and a rotation does not show it again. With [exerciseName] the record
 * was set on that exercise just before a superset jump (LOG-11) brought the user here, and the notice names it.
 */
@Composable
internal fun RecordNotice(
    show: Boolean,
    exerciseName: String?,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit,
) {
    val message =
        if (exerciseName == null) {
            stringResource(R.string.training_record_notice)
        } else {
            stringResource(R.string.training_record_notice_for, exerciseName)
        }
    val currentMessage by rememberUpdatedState(message)
    val currentOnShown by rememberUpdatedState(onShown)
    val currentShow by rememberUpdatedState(show)
    LaunchedEffect(Unit) {
        snapshotFlow { currentShow }.filter { it }.collect {
            currentOnShown()
            snackbarHostState.showSnackbar(currentMessage)
        }
    }
}
