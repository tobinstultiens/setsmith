package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * The calendar (PRG-05, layout UI-11): the one-line top bar, under it one month row (or, in the list view, the
 * number of workouts), then the month grid and the selected day's panel at the bottom, or the list.
 */
@Composable
fun CalendarScreen(
    state: CalendarUiState,
    actions: CalendarActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { CalendarTopBar(state, actions) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (!state.isPicker && state.filter.isActive) FilterBanner(state.filter, actions.onFilterClear)
            when (state.view) {
                CalendarView.MONTH -> MonthContent(state, actions)
                CalendarView.LIST -> ListContent(state, actions)
            }
        }
    }
    if (state.filter.isDialogOpen) FilterDialog(state.filter, actions)
}

/** The month row: [onPrevious], the month with its workout count, [onNext]. */
@Composable
internal fun CalendarHeader(
    title: String?,
    count: Int,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.MinTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onPrevious != null) {
            IconButton(onClick = onPrevious) {
                Icon(SetsmithIcons.ChevronLeft, contentDescription = stringResource(R.string.calendar_previous_month))
            }
        }
        val countText = workoutCountText(count)
        val color = MaterialTheme.colorScheme.primary
        val countColor = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            text =
                buildAnnotatedString {
                    if (title != null) {
                        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Medium, fontSize = 16.sp)) {
                            append(title)
                        }
                        append(" · ")
                    }
                    withStyle(SpanStyle(color = countColor, fontWeight = FontWeight.Normal, fontSize = 13.sp)) {
                        append(countText)
                    }
                },
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = if (onPrevious == null) Spacing.Lg else Spacing.Xs)
                    .semantics { heading() },
        )
        if (onNext != null) {
            IconButton(onClick = onNext) {
                Icon(SetsmithIcons.ChevronRight, contentDescription = stringResource(R.string.calendar_next_month))
            }
        }
    }
}

/** The month name with its year in the device language, "December 2026". */
@Composable
internal fun monthTitle(month: YearMonth): String {
    val locale = LocalConfiguration.current.locales[0]
    return month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
}

/** "3 workouts" for the month row. */
@Composable
internal fun workoutCountText(count: Int): String = pluralStringResource(R.plurals.calendar_workout_count, count, count)

@PreviewLightDark
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.of(2026, 12, 2)
    SetsmithTheme {
        CalendarScreen(
            state =
                CalendarUiState(
                    isPicker = false,
                    month = YearMonth.of(2026, 12),
                    today = today,
                    selectedDate = today,
                    isLoading = false,
                    workoutCount = 2,
                    dots =
                        mapOf(
                            today to
                                DayDotsUi(
                                    listOf(0xFFE53935.toInt(), 0xFF1E88E5.toInt()),
                                    0,
                                    listOf("Chest", "Back"),
                                ),
                            today.minusDays(3) to DayDotsUi(listOf(0xFF6D4C41.toInt()), 0, listOf("Legs")),
                        ),
                    panel =
                        DayPanelUi(
                            date = today,
                            exercises = emptyList(),
                            comment = "Short on time.",
                            categoryNames = listOf("Chest", "Back"),
                        ),
                ),
            actions = CalendarActions(),
        )
    }
}
