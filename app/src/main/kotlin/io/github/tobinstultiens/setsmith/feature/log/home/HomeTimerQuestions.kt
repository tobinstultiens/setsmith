package io.github.tobinstultiens.setsmith.feature.log.home

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeProblem
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.LocalClock
import io.github.tobinstultiens.setsmith.shared.formatTimeOfDay
import io.github.tobinstultiens.setsmith.shared.formatTimerDuration
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** The timer's open dialog, question and permission step, if any (LOG-10). */
@Composable
internal fun TimerDialogs(
    timer: HomeTimerUi?,
    actions: HomeTimerActions,
) {
    timer ?: return
    timer.entry?.let { WorkoutTimeEntryDialog(it, actions.entry) }
    timer.question?.let { TimerQuestionDialog(it, actions) }
    if (timer.permission == TimerPermissionStep.REASON) TimerPermissionDialog(actions)
}

/** Why the notification permission is wanted, before the system asks (once, Android 13 and later). */
@Composable
private fun TimerPermissionDialog(actions: HomeTimerActions) {
    AlertDialog(
        onDismissRequest = actions.onPermissionNotNow,
        title = { Text(stringResource(R.string.timer_permission_title)) },
        text = { Text(stringResource(R.string.timer_permission_text)) },
        confirmButton = {
            TextButton(onClick = actions.onPermissionContinue) {
                Text(stringResource(R.string.timer_permission_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onPermissionNotNow) {
                Text(stringResource(R.string.timer_permission_not_now))
            }
        },
    )
}

/** The question before a change to the timer; it states the times concerned. */
@Composable
private fun TimerQuestionDialog(
    question: TimerQuestion,
    actions: HomeTimerActions,
) {
    val locale = LocalConfiguration.current.locales[0]
    val (title, text, confirm) =
        when (question) {
            is TimerQuestion.Clear -> {
                Triple(
                    stringResource(R.string.timer_clear_title),
                    stringResource(R.string.timer_clear_text, transferDate(question.time.date, locale)),
                    stringResource(R.string.timer_clear_confirm),
                )
            }

            is TimerQuestion.Resume -> {
                Triple(
                    stringResource(R.string.timer_resume_title),
                    stringResource(R.string.timer_resume_text, shownTime(question.time.start), endText(question.time)),
                    stringResource(R.string.timer_resume_confirm),
                )
            }

            is TimerQuestion.Restart -> {
                Triple(
                    stringResource(R.string.timer_restart_title),
                    stringResource(R.string.timer_restart_text, shownTime(question.time.start), endText(question.time)),
                    stringResource(R.string.timer_restart_confirm),
                )
            }

            is TimerQuestion.OtherRunning -> {
                Triple(
                    stringResource(R.string.timer_other_title),
                    stringResource(
                        R.string.timer_other_text,
                        transferDate(question.other.date, locale),
                        shownTime(question.other.start),
                    ),
                    stringResource(R.string.timer_other_stop_and_start),
                )
            }
        }
    AlertDialog(
        onDismissRequest = actions.onQuestionDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = actions.onQuestionConfirm) { Text(confirm) } },
        dismissButton = {
            Row {
                if (question is TimerQuestion.OtherRunning) {
                    TextButton(onClick = actions.onEnterOtherEnd) {
                        Text(stringResource(R.string.timer_other_enter_end))
                    }
                }
                TextButton(onClick = actions.onQuestionDismiss) { Text(stringResource(R.string.timer_cancel)) }
            }
        },
    )
}

@Composable
private fun endText(time: WorkoutTime): String = time.end?.let { shownTime(it) }.orEmpty()

/** Shows the timer's [message] in [snackbar], then reports it shown. */
@Composable
internal fun TimerMessages(
    snackbar: SnackbarHostState,
    message: TimerMessage?,
    onShown: () -> Unit,
) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(timerMessageText(message, resources))
            currentOnShown()
        }
    }
}

internal fun timerMessageText(
    message: TimerMessage,
    resources: Resources,
): String =
    when (message) {
        TimerMessage.CHANGED -> resources.getString(R.string.timer_message_changed)
        TimerMessage.OTHER_RUNNING -> resources.getString(R.string.timer_message_other_running)
    }
