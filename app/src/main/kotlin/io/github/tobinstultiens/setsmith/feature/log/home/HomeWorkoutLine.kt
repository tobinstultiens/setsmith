package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.formatDurationInWords
import io.github.tobinstultiens.setsmith.shared.formatTimerDuration
import io.github.tobinstultiens.setsmith.shared.rememberElapsed
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The slim line under the day bar: the day's workout time and the workout comment on one line, each part only when
 * it exists. The line is not shown at all when [time] and [comment] are both null. Tapping the time opens the dialog
 * to enter or correct the times ([onTimeClick]), tapping the comment the dialog to change the comment
 * ([onCommentClick]); starting and stopping the timer is in the overflow menu. The comment takes the room that is
 * left on one line with an ellipsis; its full text is in the dialog.
 */
@Composable
internal fun WorkoutLine(
    time: WorkoutTime?,
    comment: String?,
    onTimeClick: () -> Unit,
    onCommentClick: () -> Unit,
) {
    if (time == null && comment == null) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg).testTag(WORKOUT_LINE_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        if (time != null) TimePart(time, onTimeClick)
        if (comment != null) CommentPart(comment, onCommentClick, Modifier.weight(1f))
    }
}

@Composable
private fun TimePart(
    time: WorkoutTime,
    onClick: () -> Unit,
) {
    // Running, it ticks from the stored start; finished or stopped, it is the record's length in hours and minutes.
    val elapsed = rememberElapsed(time)
    val resources = LocalResources.current
    val text = if (time.isRunning) formatTimerDuration(elapsed, locale()) else formatDurationInWords(elapsed, resources)
    val description = stringResource(R.string.home_workout_line_time, text)
    Row(
        modifier =
            Modifier
                .testTag(TIMER_VALUE_TAG)
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(
                    onClickLabel = stringResource(R.string.home_workout_time_edit),
                    role = Role.Button,
                    onClick = onClick,
                ).semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        Icon(
            imageVector = SetsmithIcons.Timer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CommentPart(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier =
            modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(
                    onClickLabel = stringResource(R.string.home_workout_comment_edit),
                    role = Role.Button,
                    onClick = onClick,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        Icon(
            imageVector = SetsmithIcons.CommentFilled,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The test tag of the slim line of time and comment. */
internal const val WORKOUT_LINE_TAG = "home_workout_line"

/** The test tag of the time part of the slim line, whose text is the elapsed or finished duration. */
internal const val TIMER_VALUE_TAG = "home_timer_value"

@PreviewLightDark
@Composable
private fun WorkoutLinePreview() {
    val date = LocalDate.of(2026, 12, 2)
    val start = TimePoint(Instant.parse("2026-12-02T17:05:00Z"), ZoneOffset.UTC)
    val end = TimePoint(Instant.parse("2026-12-02T17:57:00Z"), ZoneOffset.UTC)
    SetsmithTheme {
        Column {
            WorkoutLine(WorkoutTime(date, start, end), "Good session, slept well", {}, {})
            WorkoutLine(WorkoutTime(date, start, end), null, {}, {})
            WorkoutLine(null, "Good session, slept well", {}, {})
        }
    }
}
