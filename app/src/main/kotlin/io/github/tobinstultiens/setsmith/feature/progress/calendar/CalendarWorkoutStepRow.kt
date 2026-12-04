package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Test tags of the previous-workout and next-workout controls. */
internal const val PREVIOUS_WORKOUT_TAG = "calendar-previous-workout"
internal const val NEXT_WORKOUT_TAG = "calendar-next-workout"

/**
 * The previous-workout and next-workout controls, a row of their own under the view and filter buttons so the month
 * arrows of the header keep their place: each says which day it goes to, or, when it is off, why ("No earlier
 * workout"). They follow the filter, so with one on they skip the days it hides.
 */
@Composable
internal fun WorkoutStepRow(
    state: CalendarUiState,
    actions: CalendarActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WorkoutStepButton(
            label = stringResource(R.string.calendar_previous_workout),
            target = state.previousWorkout,
            noneText = stringResource(R.string.calendar_no_earlier_workout),
            onClick = actions.onPreviousWorkoutClick,
            modifier = Modifier.weight(1f).testTag(PREVIOUS_WORKOUT_TAG),
        )
        WorkoutStepButton(
            label = stringResource(R.string.calendar_next_workout),
            target = state.nextWorkout,
            noneText = stringResource(R.string.calendar_no_later_workout),
            onClick = actions.onNextWorkoutClick,
            modifier = Modifier.weight(1f).testTag(NEXT_WORKOUT_TAG),
        )
    }
}

@Composable
private fun WorkoutStepButton(
    label: String,
    target: LocalDate?,
    noneText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        enabled = target != null,
        modifier = modifier.heightIn(min = Spacing.MinTouchTarget),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            Text(
                text = target?.let { shortDate(it) } ?: noneText,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A date in the device language, "Dec 2, 2026". */
@Composable
private fun shortDate(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
}
