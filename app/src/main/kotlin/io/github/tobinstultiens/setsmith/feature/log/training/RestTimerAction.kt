package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerView
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.shared.formatRestRemaining
import io.github.tobinstultiens.setsmith.shared.rememberRestTimerView

/**
 * The rest timer's action in the top bar (TLS-01, UI-03): an hourglass while the timer is idle; the time left, in the
 * same slot, while it runs or is paused, read out with what it is ("Rest timer, 1:05 left"). The time left ticks from
 * the stored end.
 */
@Composable
internal fun restTimerBarAction(
    timer: RestTimerState,
    onClick: () -> Unit,
): TopBarAction {
    val locale = LocalConfiguration.current.locales[0]
    return when (val view = rememberRestTimerView(timer)) {
        RestTimerView.Idle -> {
            TopBarAction(SetsmithIcons.Hourglass, stringResource(R.string.rest_timer_action), onClick = onClick)
        }

        is RestTimerView.Running -> {
            remainingAction(formatRestRemaining(view.remaining, locale), true, onClick)
        }

        is RestTimerView.Paused -> {
            remainingAction(formatRestRemaining(view.remaining, locale), false, onClick)
        }
    }
}

@Composable
private fun remainingAction(
    remaining: String,
    isRunning: Boolean,
    onClick: () -> Unit,
): TopBarAction {
    val description = if (isRunning) R.string.rest_timer_action_running else R.string.rest_timer_action_paused
    return TopBarAction(
        SetsmithIcons.Hourglass,
        stringResource(description, remaining),
        text = remaining,
        onClick = onClick,
    )
}

/** Why the notification permission is wanted, before the system asks (once, Android 13 and later). */
@Composable
internal fun RestTimerPermissionDialog(actions: RestTimerActions) {
    AlertDialog(
        onDismissRequest = actions.onPermissionNotNow,
        title = { Text(stringResource(R.string.rest_timer_permission_title)) },
        text = { Text(stringResource(R.string.rest_timer_permission_text)) },
        confirmButton = {
            TextButton(onClick = actions.onPermissionContinue) {
                Text(stringResource(R.string.rest_timer_permission_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onPermissionNotNow) {
                Text(stringResource(R.string.rest_timer_permission_not_now))
            }
        },
    )
}
