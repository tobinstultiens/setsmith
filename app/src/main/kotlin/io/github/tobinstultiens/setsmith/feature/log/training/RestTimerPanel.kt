package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.RestDurationError
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimerRules
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerView
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.TimeEntry
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.LocalClock
import io.github.tobinstultiens.setsmith.shared.formatRestRemaining
import io.github.tobinstultiens.setsmith.shared.formatRestTime
import io.github.tobinstultiens.setsmith.shared.rememberRestTimerView
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.roundToInt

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
    description: Int,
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

/**
 * The rest timer's panel (a bottom sheet): the time left (or the duration while idle), the duration to start with,
 * Start or Pause / Resume and Reset, and the options. Closing it leaves the timer as it is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RestTimerPanelSheet(
    ui: RestTimerUi,
    actions: RestTimerActions,
) {
    ModalBottomSheet(
        onDismissRequest = actions.onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        RestTimerPanelContent(ui, actions)
    }
}

/** The content of [RestTimerPanelSheet], apart from the sheet so tests and previews can show it. */
@Composable
internal fun RestTimerPanelContent(
    ui: RestTimerUi,
    actions: RestTimerActions,
) {
    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        SectionHeader(stringResource(R.string.rest_timer_title))
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            val view = rememberRestTimerView(ui.timer)
            TimeLeft(view, ui.durationSeconds)
            Controls(view, ui.canStart, actions)
            DurationEntry(ui, actions.onDurationChange)
        }
        SectionHeader(stringResource(R.string.rest_timer_options))
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)) {
            OptionRows(ui.options, ui.markSetsComplete, actions.onOptionsChange)
        }
    }
}

@Composable
private fun TimeLeft(
    view: RestTimerView,
    durationSeconds: Long,
) {
    val locale = LocalConfiguration.current.locales[0]
    val (time, label) =
        when (view) {
            RestTimerView.Idle -> formatRestTime(durationSeconds, locale) to R.string.rest_timer_state_idle
            is RestTimerView.Running -> formatRestRemaining(view.remaining, locale) to R.string.rest_timer_state_running
            is RestTimerView.Paused -> formatRestRemaining(view.remaining, locale) to R.string.rest_timer_state_paused
        }
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = time,
            style = MaterialTheme.typography.displayMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { stateDescription = time },
        )
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Controls(
    view: RestTimerView,
    canStart: Boolean,
    actions: RestTimerActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        val buttonModifier = Modifier.weight(1f).heightIn(min = Spacing.MinTouchTarget)
        when (view) {
            RestTimerView.Idle -> {
                Button(onClick = actions.onStart, enabled = canStart, modifier = buttonModifier) {
                    Text(stringResource(R.string.rest_timer_start))
                }
            }

            is RestTimerView.Running -> {
                Button(onClick = actions.onPause, modifier = buttonModifier) {
                    Text(stringResource(R.string.rest_timer_pause))
                }
                OutlinedButton(onClick = actions.onReset, modifier = buttonModifier) {
                    Text(stringResource(R.string.rest_timer_reset))
                }
            }

            is RestTimerView.Paused -> {
                Button(onClick = actions.onResume, modifier = buttonModifier) {
                    Text(stringResource(R.string.rest_timer_resume))
                }
                OutlinedButton(onClick = actions.onReset, modifier = buttonModifier) {
                    Text(stringResource(R.string.rest_timer_reset))
                }
            }
        }
    }
    if (view != RestTimerView.Idle) {
        TextButton(
            onClick = actions.onStart,
            enabled = canStart,
            modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(stringResource(R.string.rest_timer_restart))
        }
    }
}

@Composable
private fun DurationEntry(
    ui: RestTimerUi,
    onChange: (Long) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Text(stringResource(R.string.rest_timer_duration), style = MaterialTheme.typography.labelLarge)
    TimeEntry(seconds = ui.durationSeconds, onSecondsChange = onChange, showHours = false)
    val error =
        when (ui.durationError) {
            RestDurationError.TOO_SHORT -> {
                stringResource(R.string.rest_timer_too_short)
            }

            RestDurationError.TOO_LONG -> {
                stringResource(
                    R.string.rest_timer_too_long,
                    (RestTimerRules.MAX_SECONDS / Durations.SECONDS_PER_MINUTE).toInt(),
                )
            }

            null -> {
                null
            }
        }
    if (error != null) {
        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    ui.exerciseRestSeconds?.let { rest ->
        Text(
            text = stringResource(R.string.rest_timer_exercise_default, formatRestTime(rest, locale)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OptionRows(
    options: RestTimerOptions,
    markSetsComplete: Boolean,
    onChange: (RestTimerOptions) -> Unit,
) {
    val autoStartDescription =
        if (markSetsComplete) R.string.rest_timer_auto_start_on_tick else R.string.rest_timer_auto_start_on_save
    SwitchRow(
        label = stringResource(R.string.rest_timer_auto_start),
        description = stringResource(autoStartDescription),
        checked = options.autoStart,
    ) { onChange(options.copy(autoStart = it)) }
    SwitchRow(stringResource(R.string.rest_timer_vibrate), null, options.vibrate) {
        onChange(options.copy(vibrate = it))
    }
    SwitchRow(stringResource(R.string.rest_timer_beep), null, options.beep) { onChange(options.copy(beep = it)) }
    if (options.beep) VolumeSlider(options, onChange)
}

@Composable
private fun SwitchRow(
    label: String,
    description: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Switch) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // The row is the control; the switch only shows its state.
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun VolumeSlider(
    options: RestTimerOptions,
    onChange: (RestTimerOptions) -> Unit,
) {
    val label = stringResource(R.string.rest_timer_beep_volume)
    val value = stringResource(R.string.rest_timer_beep_volume_value, options.beepVolumePercent)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Md)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = options.beepVolumePercent.toFloat(),
            onValueChange = { onChange(options.copy(beepVolumePercent = it.roundToInt())) },
            valueRange = RestTimerOptions.MIN_BEEP_VOLUME.toFloat()..RestTimerOptions.MAX_BEEP_VOLUME.toFloat(),
            steps = VOLUME_STEPS,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

// The slider's stops between its ends: 20, 30, ... 90.
private const val VOLUME_STEPS =
    (RestTimerOptions.MAX_BEEP_VOLUME - RestTimerOptions.MIN_BEEP_VOLUME) / RestTimerOptions.BEEP_VOLUME_STEP - 1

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

@PreviewLightDark
@Composable
private fun RestTimerPanelPreview() {
    val now = Instant.parse("2026-12-03T18:00:00Z")
    SetsmithTheme {
        CompositionLocalProvider(LocalClock provides Clock.fixed(now, ZoneOffset.UTC)) {
            Surface {
                RestTimerPanelContent(
                    RestTimerUi(timer = RestTimerState.Running(now.plusSeconds(65), 90), exerciseRestSeconds = 90),
                    RestTimerActions(),
                )
            }
        }
    }
}
