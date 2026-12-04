package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.SupersetHeader
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Tag of the panel of the selected day, for tests. */
internal const val DAY_PANEL_TAG = "calendar-day-panel"

/** The panel of the selected day: its comment, exercises and sets, "Go to day" and "Close". Empty without a selection. */
@Composable
internal fun DayPanelSection(
    state: CalendarUiState,
    actions: CalendarActions,
    scrollable: Boolean,
    modifier: Modifier = Modifier,
) {
    val panel = state.panel ?: return
    Column(modifier = modifier.fillMaxWidth().testTag(DAY_PANEL_TAG)) {
        val locale = LocalConfiguration.current.locales[0]
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.Lg, end = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = panel.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(onClick = actions.onPanelDismiss, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                Text(stringResource(R.string.calendar_panel_close))
            }
            Button(
                onClick = { actions.onGoToDay(panel.date) },
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.calendar_panel_go_to_day))
            }
        }
        Column(
            modifier =
                if (scrollable) Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()) else Modifier,
        ) {
            DayDetails(panel.comment, panel.exercises, showEmptyText = true, onExerciseClick = actions.onExerciseClick)
        }
    }
}

/** A day's workout comment and its exercises with their sets; [showEmptyText] says "no workout" when there is nothing. */
@Composable
internal fun DayDetails(
    comment: String?,
    exercises: List<CalendarExerciseUi>,
    showEmptyText: Boolean,
    onExerciseClick: ((exerciseId: Long) -> Unit)? = null,
) {
    if (comment != null) {
        Text(
            text = stringResource(R.string.calendar_panel_comment, comment),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
        )
    }
    if (exercises.isEmpty()) {
        if (showEmptyText && comment == null) {
            Text(
                text = stringResource(R.string.calendar_panel_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
            )
        }
        return
    }
    ExerciseSets(exercises, onExerciseClick)
}

/**
 * The exercises with one line per set, formatted as the home screen does. The exercises of a superset (LOG-11) have
 * its name above the first one and a bar in its colour beside them, as on the home screen. With [onExerciseClick] each
 * exercise's name is a button that opens the exercise's overview, announced as "View history of ...".
 */
@Composable
internal fun ExerciseSets(
    exercises: List<CalendarExerciseUi>,
    onExerciseClick: ((exerciseId: Long) -> Unit)? = null,
) {
    val locale = LocalConfiguration.current.locales[0]
    val labels = unitLabels()
    val formatters =
        remember(locale, labels) {
            UnitSystem.entries.associateWith { SetFormatter(it, locale, labels) }
        }
    exercises.forEachIndexed { index, exercise ->
        val superset = exercise.superset
        if (superset != null && exercises.getOrNull(index - 1)?.superset?.id != superset.id) {
            SupersetHeader(superset)
        }
        val membership = supersetMembership(superset)
        ExerciseHeader(exercise, superset, membership, onExerciseClick)
        val formatter = formatters.getValue(exercise.weightUnit)
        for (numbered in exercise.sets) {
            val summary = formatter.format(numbered.set, exercise.type)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .supersetBar(superset?.color)
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Xs)
                        .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                Text(
                    text = numbered.number.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(Spacing.Xl),
                )
                Column {
                    Text(text = summary, style = MaterialTheme.typography.bodyLarge)
                    if (numbered.set.comment.isNotEmpty()) {
                        Text(
                            text = numbered.set.comment,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** The name of an exercise above its sets; a button to its overview when [onExerciseClick] is given. */
@Composable
private fun ExerciseHeader(
    exercise: CalendarExerciseUi,
    superset: SupersetLabel?,
    membership: String?,
    onExerciseClick: ((exerciseId: Long) -> Unit)?,
) {
    val modifier =
        Modifier
            .supersetBar(superset?.color)
            .let { if (superset != null) it.testTag(supersetBarTag(exercise.exerciseId)) else it }
            .semantics { if (membership != null) stateDescription = membership }
    if (onExerciseClick == null) {
        SectionHeader(title = exercise.name, modifier = modifier)
    } else {
        val label = stringResource(R.string.calendar_panel_open_exercise, exercise.name)
        Box(
            modifier =
                modifier
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(onClickLabel = label, role = Role.Button) { onExerciseClick(exercise.exerciseId) },
            contentAlignment = Alignment.BottomStart,
        ) {
            SectionHeader(title = exercise.name)
        }
    }
}

/** The short name of a weight unit, "kg" or "lb". */
@Composable
internal fun weightUnitLabel(system: UnitSystem): String =
    stringResource(if (system == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds)

/** A date in the long form of the device language. */
@Composable
internal fun longDate(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
}
