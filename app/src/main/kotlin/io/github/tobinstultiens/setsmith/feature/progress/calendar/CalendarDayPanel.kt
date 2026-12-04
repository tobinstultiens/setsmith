package io.github.tobinstultiens.setsmith.feature.progress.calendar

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryAction
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionRow
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Tags of the panel of the selected day, its block of exercises and its step controls, for tests. */
internal const val DAY_PANEL_TAG = "calendar-day-panel"
internal const val DAY_PANEL_BLOCK_TAG = "calendar-day-panel-block"
internal const val PREVIOUS_WORKOUT_TAG = "calendar-previous-workout"
internal const val NEXT_WORKOUT_TAG = "calendar-next-workout"

private val PanelCorner = 20.dp
private val ExerciseLineHeight = Spacing.MinTouchTarget

/**
 * The panel of the selected day, at the bottom of the screen on a tinted rounded surface: a header with the arrows to
 * the previous and the next workout (which follow the filter and are off at the ends) around the date and, under it,
 * the day's categories and duration; one block with a line per exercise (name, set count and top set; a tap opens the
 * exercise's overview); and the full-width "Open day" button. It is at most half the screen high: the block of
 * exercises scrolls inside it when there are more lines than fit. Nothing without a selected day.
 */
@Composable
internal fun DayPanel(
    state: CalendarUiState,
    actions: CalendarActions,
    modifier: Modifier = Modifier,
) {
    val panel = state.panel ?: return
    val maxHeight = (LocalConfiguration.current.screenHeightDp / 2).dp
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .clip(RoundedCornerShape(topStart = PanelCorner, topEnd = PanelCorner))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(top = Spacing.Xs)
                .testTag(DAY_PANEL_TAG),
    ) {
        PanelHeader(panel, state, actions)
        if (panel.exercises.isNotEmpty() || panel.comment != null) {
            ExerciseBlock(panel, actions.onExerciseClick, Modifier.weight(1f, fill = false))
        }
        PrimaryActionRow(
            first = PrimaryAction(stringResource(R.string.calendar_panel_open_day), { actions.onGoToDay(panel.date) }),
            modifier = Modifier.padding(bottom = Spacing.Sm),
        )
    }
}

@Composable
private fun PanelHeader(
    panel: DayPanelUi,
    state: CalendarUiState,
    actions: CalendarActions,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepButton(
            target = state.previousWorkout,
            icon = SetsmithIcons.ChevronLeft,
            enabledLabel = R.string.calendar_previous_workout_on,
            disabledLabel = R.string.calendar_no_earlier_workout,
            onClick = actions.onPreviousWorkoutClick,
            modifier = Modifier.testTag(PREVIOUS_WORKOUT_TAG),
        )
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            val locale = LocalConfiguration.current.locales[0]
            Text(
                text = panelDateTitle(panel.date, locale, state.today.year),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            val summary = panelSummary(panel)
            if (summary.isNotEmpty()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        StepButton(
            target = state.nextWorkout,
            icon = SetsmithIcons.ChevronRight,
            enabledLabel = R.string.calendar_next_workout_on,
            disabledLabel = R.string.calendar_no_later_workout,
            onClick = actions.onNextWorkoutClick,
            modifier = Modifier.testTag(NEXT_WORKOUT_TAG),
        )
    }
}

/** A 48 dp arrow to the workout on [target], named with its date; off, and named for why, when there is none. */
@Composable
private fun StepButton(
    target: LocalDate?,
    icon: ImageVector,
    enabledLabel: Int,
    disabledLabel: Int,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val description =
        if (target == null) {
            stringResource(disabledLabel)
        } else {
            stringResource(enabledLabel, target.format(monthDayFormatter(locale)))
        }
    IconButton(
        onClick = onClick,
        enabled = target != null,
        modifier = modifier,
        colors =
            IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA),
            ),
    ) {
        Icon(icon, contentDescription = description)
    }
}

private const val DISABLED_ALPHA = 0.38f

/** The second line of the header: the day's categories and duration, or "No workout". */
@Composable
private fun panelSummary(panel: DayPanelUi): String {
    if (panel.exercises.isEmpty()) return stringResource(R.string.calendar_panel_no_workout)
    val parts = mutableListOf<String>()
    if (panel.categoryNames.isNotEmpty()) parts += panel.categoryNames.joinToString(", ")
    panel.duration?.let { parts += durationText(it) }
    return parts.joinToString(" · ")
}

@Composable
private fun durationText(duration: Duration): String {
    val minutes = duration.toMinutes()
    return if (minutes < MINUTES_PER_HOUR) {
        stringResource(R.string.calendar_panel_duration_minutes, minutes)
    } else {
        stringResource(R.string.calendar_panel_duration_hours, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    }
}

private const val MINUTES_PER_HOUR = 60

/** The white rounded block of the day's exercises, one 48 dp line each; the block scrolls when it is cut short. */
@Composable
private fun ExerciseBlock(
    panel: DayPanelUi,
    onExerciseClick: (exerciseId: Long) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier =
            modifier
                .padding(start = Spacing.Md, end = Spacing.Md, top = Spacing.Xs, bottom = Spacing.Xs)
                .clip(RoundedCornerShape(Spacing.BlockCorner))
                .background(MaterialTheme.colorScheme.surface)
                .verticalScroll(rememberScrollState())
                .testTag(DAY_PANEL_BLOCK_TAG),
    ) {
        if (panel.comment != null) {
            Text(
                text = stringResource(R.string.calendar_panel_comment, panel.comment),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            )
        }
        val locale = LocalConfiguration.current.locales[0]
        val labels = unitLabels()
        val formatters =
            remember(locale, labels) { UnitSystem.entries.associateWith { SetFormatter(it, locale, labels) } }
        panel.exercises.forEachIndexed { index, exercise ->
            if (index > 0 || panel.comment != null) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ExerciseLine(exercise, formatters.getValue(exercise.weightUnit), onExerciseClick)
        }
    }
}

/** One exercise: its name at the start, "4 sets · top 67.5 kg × 5" at the end; a tap opens its overview. */
@Composable
private fun ExerciseLine(
    exercise: CalendarExerciseUi,
    formatter: SetFormatter,
    onClick: (exerciseId: Long) -> Unit,
) {
    val superset = exercise.superset
    val membership = supersetMembership(superset)
    val label = stringResource(R.string.calendar_panel_open_exercise, exercise.name)
    val sets = pluralStringResource(R.plurals.calendar_exercise_sets, exercise.sets.size, exercise.sets.size)
    val summary =
        exercise.topSet?.let {
            stringResource(R.string.calendar_exercise_summary_top, sets, formatter.format(it, exercise.type))
        }
            ?: sets
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ExerciseLineHeight)
                .supersetBar(superset?.color)
                .let { if (superset != null) it.testTag(supersetBarTag(exercise.exerciseId)) else it }
                .clickable(onClickLabel = label, role = Role.Button) { onClick(exercise.exerciseId) }
                .semantics { if (membership != null) stateDescription = membership }
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = exercise.name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = SUMMARY_SIZE),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private val SUMMARY_SIZE = 13.sp

/** "Friday, December 4" in the locale's order, with the year in any year but the current one. */
internal fun panelDateTitle(
    date: LocalDate,
    locale: Locale,
    currentYear: Int,
): String {
    val skeleton = if (date.year == currentYear) "EEEEMMMMd" else "EEEEMMMMdy"
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}

/** "December 3": the date an arrow goes to, for TalkBack. */
private fun monthDayFormatter(locale: Locale): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMMd"), locale)
