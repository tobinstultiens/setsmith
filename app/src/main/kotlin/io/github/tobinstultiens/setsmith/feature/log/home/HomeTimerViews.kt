package io.github.tobinstultiens.setsmith.feature.log.home

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.LocalClock
import io.github.tobinstultiens.setsmith.shared.formatTimeOfDay
import io.github.tobinstultiens.setsmith.shared.formatTimerDuration
import io.github.tobinstultiens.setsmith.shared.rememberElapsed
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale

/**
 * What the timer controls do (LOG-10). The row's button starts or stops; its menu enters or corrects the times,
 * resumes, restarts or clears them, and switches the two automatic options. The rest answers the dialogs, the
 * questions and the notices.
 */
data class HomeTimerActions(
    val onStart: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onEntryOpen: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onRestart: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onAutoStartChange: (Boolean) -> Unit = {},
    val onAutoStopChange: (Boolean) -> Unit = {},
    val onShowDay: (LocalDate) -> Unit = {},
    val onGoToToday: () -> Unit = {},
    val onTodayNoticeDismiss: () -> Unit = {},
    val entry: HomeTimerEntryActions = HomeTimerEntryActions(),
    val onQuestionConfirm: () -> Unit = {},
    val onQuestionDismiss: () -> Unit = {},
    val onEnterOtherEnd: () -> Unit = {},
    val onPermissionContinue: () -> Unit = {},
    val onPermissionNotNow: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)

/** What the hand-entry dialog does: pick the start or end (null: no end), save, clear (asks first), close. */
data class HomeTimerEntryActions(
    val onStartChange: (LocalTime) -> Unit = {},
    val onEndChange: (LocalTime?) -> Unit = {},
    val onSave: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/**
 * The timer row under the day: what the timer of the selected day shows (not started, running with the elapsed time
 * ticking from its stored start, or the finished duration), the Start or Stop button, and the timer's menu. Below it,
 * a running timer of another day and the date change, when there is one.
 */
@Composable
internal fun TimerSection(
    timer: HomeTimerUi,
    actions: HomeTimerActions,
) {
    if (timer.showsRow) TimerRow(timer, actions)
    timer.otherRunning?.takeIf { timer.isToday }?.let { other ->
        TimerNotice(
            text = stringResource(R.string.timer_other_running, transferDate(other.date, locale())),
            action = stringResource(R.string.timer_other_running_show),
            onAction = { actions.onShowDay(other.date) },
        )
    }
    timer.todayIsNow?.let { today ->
        TimerNotice(
            text = stringResource(R.string.timer_today_is_now, transferDate(today, locale())),
            action = stringResource(R.string.timer_today_go),
            onAction = actions.onGoToToday,
            onDismiss = actions.onTodayNoticeDismiss,
        )
    }
}

@Composable
private fun locale(): Locale = LocalConfiguration.current.locales[0]

@Composable
private fun TimerRow(
    timer: HomeTimerUi,
    actions: HomeTimerActions,
) {
    val time = timer.time
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(start = Spacing.Lg)
                .testTag(TIMER_ROW_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        TimerValue(timer, Modifier.weight(1f))
        when {
            time?.isRunning == true -> {
                Button(onClick = actions.onStop, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                    Text(stringResource(R.string.timer_stop))
                }
            }

            timer.canStart -> {
                OutlinedButton(onClick = actions.onStart, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                    Text(stringResource(R.string.timer_start))
                }
            }
        }
        TimerMenu(timer, actions)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** What the timer of the day shows: not started, the elapsed time while it runs, or the finished duration. */
@Composable
private fun TimerValue(
    timer: HomeTimerUi,
    modifier: Modifier,
) {
    val time = timer.time
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.timer_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when {
            time == null -> {
                Text(stringResource(R.string.timer_not_started), style = MaterialTheme.typography.bodyLarge)
            }

            time.isRunning -> {
                Text(
                    text = formatTimerDuration(rememberElapsed(time), locale()),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag(TIMER_VALUE_TAG),
                )
                TimerDetail(stringResource(R.string.timer_running_since, shownTime(time.start)))
            }

            else -> {
                Text(
                    text = formatTimerDuration(timer.duration ?: Duration.ZERO, locale()),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag(TIMER_VALUE_TAG),
                )
                time.end?.let { end ->
                    TimerDetail(
                        stringResource(R.string.timer_finished_range, shownTime(time.start), shownTime(end)),
                    )
                }
            }
        }
    }
}

@Composable
private fun TimerDetail(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A time of a record as the user saw it then, in the device's 12 or 24 hour format. */
@Composable
internal fun shownTime(point: TimePoint): String = formatTimeOfDay(point.localDateTime.toLocalTime())

@Composable
private fun TimerMenu(
    timer: HomeTimerUi,
    actions: HomeTimerActions,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    @Composable
    fun Item(
        label: String,
        onClick: () -> Unit,
    ) = DropdownMenuItem(
        text = { Text(label) },
        onClick = {
            expanded = false
            onClick()
        },
    )
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.timer_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val hasTime = timer.time != null
            Item(
                stringResource(if (hasTime) R.string.timer_menu_correct else R.string.timer_menu_enter),
                actions.onEntryOpen,
            )
            if (timer.canRestart) {
                Item(stringResource(R.string.timer_menu_resume), actions.onResume)
                Item(stringResource(R.string.timer_menu_restart), actions.onRestart)
            }
            if (hasTime) Item(stringResource(R.string.timer_menu_clear), actions.onClear)
            HorizontalDivider()
            // The two options stay open in the menu, so they can be seen switched.
            OptionItem(
                label = stringResource(R.string.timer_menu_auto_start),
                checked = timer.options.autoStart,
                onChange = actions.onAutoStartChange,
            )
            OptionItem(
                label = stringResource(R.string.timer_menu_auto_stop),
                supporting = stringResource(R.string.timer_menu_auto_stop_needs).takeUnless { timer.markSetsComplete },
                checked = timer.options.autoStop,
                onChange = actions.onAutoStopChange,
            )
        }
    }
}

@Composable
private fun OptionItem(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    supporting: String? = null,
) {
    DropdownMenuItem(
        text = {
            Column {
                Text(label)
                if (supporting != null) TimerDetail(supporting)
            }
        },
        // The item is the checkbox for TalkBack: it states its role and whether it is on.
        leadingIcon = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                modifier = Modifier.clearAndSetSemantics {},
            )
        },
        onClick = { onChange(!checked) },
        modifier =
            Modifier.semantics {
                role = Role.Checkbox
                toggleableState = ToggleableState(checked)
            },
    )
}

/** A line about the timer with one action and, optionally, a way to dismiss it. */
@Composable
private fun TimerNotice(
    text: String,
    action: String,
    onAction: () -> Unit,
    onDismiss: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text(action) }
        if (onDismiss != null) TextButton(onClick = onDismiss) { Text(stringResource(R.string.timer_today_dismiss)) }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

internal const val TIMER_ROW_TAG = "home_timer_row"
internal const val TIMER_VALUE_TAG = "home_timer_value"

@PreviewLightDark
@Composable
private fun TimerSectionPreview() {
    val date = LocalDate.of(2026, 12, 2)
    val start = TimePoint(Instant.parse("2026-12-02T17:05:00Z"), ZoneOffset.ofHours(1))
    SetsmithTheme {
        CompositionLocalProvider(
            LocalClock provides Clock.fixed(Instant.parse("2026-12-02T17:47:07Z"), ZoneOffset.UTC),
        ) {
            Column {
                TimerSection(HomeTimerUi(date = date, today = date), HomeTimerActions())
                TimerSection(
                    HomeTimerUi(date = date, today = date, time = WorkoutTime(date, start)),
                    HomeTimerActions(),
                )
                TimerSection(
                    HomeTimerUi(
                        date = date.minusDays(1),
                        today = date,
                        time =
                            WorkoutTime(
                                date.minusDays(1),
                                start.copy(instant = start.instant.minusSeconds(86_400)),
                                start.copy(instant = start.instant.minusSeconds(82_000)),
                            ),
                        todayIsNow = date,
                    ),
                    HomeTimerActions(),
                )
            }
        }
    }
}
