package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.MonthGrid
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit

/** Tag of the pager of months, for tests. */
internal const val MONTH_PAGER_TAG = "calendar-month-pager"

// The pager has a page for every month from January 1950 for 200 years, which no one swipes to the end of.
private val FirstMonth = YearMonth.of(1950, 1)
private const val MONTH_COUNT = 200 * 12
private const val GRID_ROWS = 6
private val DotSize = 6.dp

private fun pageOf(month: YearMonth): Int =
    ChronoUnit.MONTHS.between(FirstMonth, month).toInt().coerceIn(
        0,
        MONTH_COUNT - 1,
    )

private fun monthOf(page: Int): YearMonth = FirstMonth.plusMonths(page.toLong())

/** The month view: header, weekday names, the swipeable grid and, below it, the panel of the selected day. */
@Composable
internal fun ColumnScope.MonthContent(
    state: CalendarUiState,
    actions: CalendarActions,
) {
    CalendarHeader(
        title = monthTitle(state.month),
        count = state.workoutCount,
        onPrevious = actions.onPreviousMonth,
        onNext = actions.onNextMonth,
    )
    WeekdayRow(state.weekStart)
    val pager = rememberPagerState(initialPage = pageOf(state.month)) { MONTH_COUNT }
    // The arrows, "Today" and a restored state move the pager; a swipe moves the month.
    LaunchedEffect(state.month) {
        val target = pageOf(state.month)
        if (pager.currentPage != target) pager.scrollToPage(target)
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { actions.onMonthChange(monthOf(it)) }
    }
    HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().testTag(MONTH_PAGER_TAG)) { page ->
        MonthGridPage(monthOf(page), state, actions.onDayClick)
    }
    if (state.isPicker) {
        Text(
            text = stringResource(R.string.calendar_pick_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(Spacing.Lg),
        )
    } else {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DayPanelSection(state, actions, scrollable = false)
    }
}

@Composable
private fun WeekdayRow(weekStart: WeekStart) {
    val locale = LocalConfiguration.current.locales[0]
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Xs)) {
        for (day in MonthGrid.weekdays(weekStart)) {
            Text(
                text = day.getDisplayName(TextStyle.SHORT, locale),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(vertical = Spacing.Xs),
            )
        }
    }
}

/** One month as rows of seven days; days of the neighbouring months are left empty. Always as tall as six rows. */
@Composable
private fun MonthGridPage(
    month: YearMonth,
    state: CalendarUiState,
    onDayClick: (LocalDate) -> Unit,
) {
    val weeks = remember(month, state.weekStart) { MonthGrid.weeks(month, state.weekStart) }
    Column(modifier = Modifier.fillMaxWidth().height(CellHeight * GRID_ROWS).padding(horizontal = Spacing.Xs)) {
        for (week in weeks) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (date in week) {
                    Box(modifier = Modifier.weight(1f).height(CellHeight)) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                dots = state.dots[date],
                                isToday = date == state.today,
                                isSelected = date == state.selectedDate,
                                onClick = { onDayClick(date) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private val CellHeight = Spacing.MinTouchTarget

@Composable
private fun DayCell(
    date: LocalDate,
    dots: DayDotsUi?,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val dateText = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    val todayText = stringResource(R.string.calendar_day_today)
    val workoutText = dots?.let { stringResource(R.string.calendar_day_workout, it.categoryNames.joinToString(", ")) }
    val description = listOfNotNull(dateText, todayText.takeIf { isToday }, workoutText).joinToString(", ")
    val colors = MaterialTheme.colorScheme
    // The cell is the 48 dp tap target; the marking is drawn a little inside it.
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(CellHeight)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    selected = isSelected
                }.testTag("calendar-day-$date"),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(Spacing.Xs / 2)
                    .clip(MaterialTheme.shapes.small)
                    .background(if (isSelected) colors.primaryContainer else Color.Transparent)
                    .then(
                        if (isToday) {
                            Modifier.border(
                                BorderStroke(2.dp, colors.primary),
                                MaterialTheme.shapes.small,
                            )
                        } else {
                            Modifier
                        },
                    ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            DayCellContent(date, dots, isToday)
        }
    }
}

@Composable
private fun ColumnScope.DayCellContent(
    date: LocalDate,
    dots: DayDotsUi?,
    isToday: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = date.dayOfMonth.toString(),
        style = MaterialTheme.typography.bodyMedium,
        color = if (isToday) colors.primary else colors.onSurface,
    )
    Row(
        modifier = Modifier.height(DotSize + 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dots != null) {
            for (color in dots.colors) {
                Box(
                    Modifier
                        .size(DotSize)
                        .clip(CircleShape)
                        .background(Color(color))
                        .testTag("calendar-dot-$date"),
                )
            }
            if (dots.hidden > 0) {
                Text(
                    text = stringResource(R.string.calendar_day_more_categories, dots.hidden),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}
