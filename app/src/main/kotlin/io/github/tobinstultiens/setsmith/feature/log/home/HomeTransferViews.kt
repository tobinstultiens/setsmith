package io.github.tobinstultiens.setsmith.feature.log.home

import android.content.res.Resources
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CommentText
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Shows [message] once in a snackbar of the returned host and then calls [onShown], so it is not shown again after
 * rotation.
 */
@Composable
internal fun rememberTransferMessages(
    message: HomeTransferMessage?,
    onShown: () -> Unit,
): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(transferMessageText(message, resources, locale))
            currentOnShown()
        }
    }
    return snackbar
}

/** The open move question and share dialog, if any. */
@Composable
internal fun TransferDialogs(
    state: HomeTransferUi,
    actions: HomeTransferActions,
) {
    state.move?.let { MoveWorkoutDialog(it, actions) }
    state.share?.let { ShareWorkoutDialog(it, actions) }
}

/** A day as the copy and move messages and questions name it, for example `Dec 2, 2026`. */
internal fun transferDate(
    date: LocalDate,
    locale: Locale,
): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

/** The text of [message] in the language of [resources]. */
internal fun transferMessageText(
    message: HomeTransferMessage,
    resources: Resources,
    locale: Locale,
): String =
    when (message) {
        is HomeTransferMessage.CopiedPrevious -> {
            resources.getQuantityString(
                R.plurals.transfer_copied_previous,
                message.setCount,
                message.setCount,
                transferDate(message.source, locale),
            )
        }

        is HomeTransferMessage.SourceEmpty -> {
            resources.getString(R.string.transfer_source_empty, transferDate(message.source, locale))
        }

        HomeTransferMessage.SourceIsTarget -> {
            resources.getString(R.string.transfer_source_same_day)
        }

        HomeTransferMessage.NoPreviousWorkout -> {
            resources.getString(R.string.transfer_no_previous)
        }

        HomeTransferMessage.MoveToSameDay -> {
            resources.getString(R.string.transfer_move_same_day)
        }

        HomeTransferMessage.NothingToMove -> {
            resources.getString(R.string.transfer_nothing_to_move)
        }

        is HomeTransferMessage.Moved -> {
            resources.getString(R.string.transfer_moved, transferDate(message.from, locale))
        }
    }

/**
 * The question before the workout moves onto a day that already has one: what is there, that the moved workout is
 * added after it and whether the comments are joined, and that the moved day's workout time is dropped when the day
 * already has one (LOG-10: that day keeps its own). When the joined comment would be too long, it says so and only
 * offers to close.
 */
@Composable
internal fun MoveWorkoutDialog(
    move: HomeMoveUi,
    actions: HomeTransferActions,
) {
    val locale = LocalConfiguration.current.locales[0]
    val target = move.plan.target
    val there = targetText(target)
    val dropsTime = WorkoutMove.dropsMovedTime(move.plan)
    val tooLong = move.refusal == MoveRefusal.COMMENT_TOO_LONG
    val message =
        buildString {
            if (move.hasChanged) append(stringResource(R.string.move_changed)).append("\n\n")
            there?.let { append(it).append(' ') }
            if (tooLong) {
                append("\n\n").append(stringResource(R.string.move_comment_too_long, CommentText.MAX_LENGTH))
            } else {
                if (there != null) append(stringResource(R.string.move_appended))
                if (move.joinsComments) append(' ').append(stringResource(R.string.move_comments_joined))
                if (dropsTime) {
                    if (there != null) append("\n\n")
                    append(stringResource(R.string.move_time_dropped))
                }
            }
        }
    AlertDialog(
        onDismissRequest = actions.onMoveDismiss,
        title = { Text(stringResource(R.string.move_title, transferDate(move.plan.to, locale))) },
        text = { Text(message) },
        confirmButton = {
            if (tooLong) {
                TextButton(onClick = actions.onMoveDismiss) { Text(stringResource(R.string.move_close)) }
            } else {
                TextButton(onClick = actions.onMoveConfirm) { Text(stringResource(R.string.move_confirm)) }
            }
        },
        dismissButton = {
            if (!tooLong) TextButton(onClick = actions.onMoveDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** What the target day of a move already has, or null when it has neither sets nor a comment. */
@Composable
private fun targetText(target: WorkoutDaySnapshot): String? {
    val exercises = pluralStringResource(R.plurals.home_delete_exercises, target.exerciseCount, target.exerciseCount)
    val sets = pluralStringResource(R.plurals.home_delete_sets, target.setCount, target.setCount)
    return when {
        target.setCount > 0 && target.comment != null -> {
            stringResource(R.string.move_target_sets_and_comment, exercises, sets)
        }

        target.setCount > 0 -> {
            stringResource(R.string.move_target_sets, exercises, sets)
        }

        target.comment != null -> {
            stringResource(R.string.move_target_comment)
        }

        else -> {
            null
        }
    }
}

/** The share dialog: the two remembered options and Share. */
@Composable
internal fun ShareWorkoutDialog(
    share: HomeShareUi,
    actions: HomeTransferActions,
) {
    val options = share.options
    AlertDialog(
        onDismissRequest = actions.onShareDismiss,
        title = { Text(stringResource(R.string.share_title)) },
        text = {
            Column {
                OptionRow(stringResource(R.string.share_include_volume), options.includeVolume) {
                    actions.onShareOptionsChange(options.copy(includeVolume = it))
                }
                OptionRow(stringResource(R.string.share_include_set_counts), options.includeSetCounts) {
                    actions.onShareOptionsChange(options.copy(includeSetCounts = it))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onShareConfirm) { Text(stringResource(R.string.share_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onShareDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** A check box with its label; the whole row toggles it. */
@Composable
private fun OptionRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, modifier = Modifier.padding(start = Spacing.Md))
    }
}

@PreviewLightDark
@Composable
private fun MoveWorkoutDialogPreview() {
    val day = LocalDate.of(2026, 12, 2)
    SetsmithTheme {
        MoveWorkoutDialog(
            HomeMoveUi(
                WorkoutMovePlan(
                    from = day,
                    to = day.plusDays(2),
                    moved = WorkoutDaySnapshot(listOf(1, 2, 3), 2, "Heavy day"),
                    target = WorkoutDaySnapshot(listOf(4, 5), 1, "Rest after"),
                ),
            ),
            HomeTransferActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun ShareWorkoutDialogPreview() {
    SetsmithTheme {
        ShareWorkoutDialog(HomeShareUi(WorkoutShareOptions(includeVolume = true)), HomeTransferActions())
    }
}
