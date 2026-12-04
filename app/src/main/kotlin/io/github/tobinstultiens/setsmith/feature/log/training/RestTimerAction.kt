package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerView
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.formatRestRemaining
import io.github.tobinstultiens.setsmith.shared.rememberRestTimerView

/**
 * The rest timer's action in the top bar (TLS-01): an hourglass while the timer is idle; the time left while it runs or
 * is paused, read out with what it is ("Rest timer, 1:05 left"). The time left ticks from the stored end.
 */
@Composable
internal fun RestTimerAction(
    timer: RestTimerState,
    onClick: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    when (val view = rememberRestTimerView(timer)) {
        RestTimerView.Idle -> {
            IconButton(onClick = onClick) {
                Icon(SetsmithIcons.Hourglass, contentDescription = stringResource(R.string.rest_timer_action))
            }
        }

        is RestTimerView.Running -> {
            RemainingButton(formatRestRemaining(view.remaining, locale), R.string.rest_timer_action_running, onClick)
        }

        is RestTimerView.Paused -> {
            RemainingButton(formatRestRemaining(view.remaining, locale), R.string.rest_timer_action_paused, onClick)
        }
    }
}

@Composable
private fun RemainingButton(
    remaining: String,
    @StringRes description: Int,
    onClick: () -> Unit,
) {
    val spoken = stringResource(description, remaining)
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = Spacing.MinTouchTarget).semantics { contentDescription = spoken },
    ) {
        Text(remaining, style = MaterialTheme.typography.titleMedium)
    }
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
