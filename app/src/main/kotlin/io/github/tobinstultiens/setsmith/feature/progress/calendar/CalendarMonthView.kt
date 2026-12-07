package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
private val DotSize = 6.dp
private val DotGap = 3.dp

private fun pageOf(month: YearMonth): Int =
    ChronoUnit.MONTHS.between(FirstMonth, month).toInt().coerceIn(
        0,
        MONTH_COUNT - 1,
    )

private fun monthOf(page: Int): YearMonth = FirstMonth.plusMonths(page.toLong())

/**
 * The month view: the month row, the weekday names, the swipeable grid and, at the bottom of the screen, the panel of
 * the selected day. The grid is as tall as the month's weeks (four to six rows of [CellHeight]), unless that leaves the
 * panel too little room for two exercise lines and the "+N more" line: then its cells shrink as far as that needs
 * ([DayPanelFit.cellHeight]), and a little further where the selected day's first exercise name wraps and would not
 * fit whole otherwise. The panel takes what is left, at most half the screen, and scrolls its exercises inside
 * itself.
 */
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
    // The first day of the week is known only once the settings are read; until then the state holds a placeholder
    // (ISO) week, which must never be drawn: a Sunday-first phone would show a Monday-first grid for as long as the
    // database takes to answer.
    if (state.isLoading) {
        Spacer(Modifier.weight(1f))
        return
    }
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
    val rows = remember(state.month, state.weekStart) { MonthGrid.weeks(state.month, state.weekStart).size }
    // The panel's room for two exercise lines and the "+N more" line, which the grid leaves free where it can (#146).
    val reserve = if (state.isPicker) DayPanelFit.PanelReserve.None else dayPanelReserve()
    val minCell = minCellHeight()
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        val blockWidth = with(LocalDensity.current) { (maxWidth - Spacing.Md * 2).roundToPx() }
        val wrapExtra = if (state.isPicker) 0.dp else firstNameWrapExtra(state.panel, blockWidth)
        val cellHeight = { weeks: Int ->
            DayPanelFit.cellHeight(weeks, maxHeight, reserve, minCell, CellHeight, CellGap, wrapExtra)
        }
        val cell = cellHeight(rows)
        Column(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().height(cell * rows + CellGap * (rows - 1)).testTag(MONTH_PAGER_TAG),
            ) { page ->
                MonthGridPage(monthOf(page), state, cellHeight, actions.onDayClick)
            }
            if (state.isPicker) {
                Text(
                    text = stringResource(R.string.calendar_pick_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.Lg),
                )
            } else {
                Spacer(Modifier.weight(1f))
                DayPanel(state, actions)
            }
        }
    }
}

/** The lowest a cell may get: the day's number and its dots, with [CellInset] above and below. */
@Composable
private fun minCellHeight(): Dp {
    val number =
        with(LocalDensity.current) {
            MaterialTheme.typography.bodyLarge.lineHeight
                .toDp()
        }
    return number + Spacing.Xs + DotSize + CellInset * 2
}

@Composable
private fun WeekdayRow(weekStart: WeekStart) {
    val locale = LocalConfiguration.current.locales[0]
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = GridPadding)) {
        for (day in MonthGrid.weekdays(weekStart)) {
            Text(
                text = day.getDisplayName(TextStyle.SHORT, locale),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f).height(WeekdayHeight).wrapContentHeight(Alignment.CenterVertically),
            )
        }
    }
}

/** One month as rows of seven days; days of the neighbouring months are left empty. */
@Composable
private fun MonthGridPage(
    month: YearMonth,
    state: CalendarUiState,
    cellHeight: (rows: Int) -> Dp,
    onDayClick: (LocalDate) -> Unit,
) {
    val weeks = remember(month, state.weekStart) { MonthGrid.weeks(month, state.weekStart) }
    val height = cellHeight(weeks.size)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = GridPadding),
        verticalArrangement = Arrangement.spacedBy(CellGap),
    ) {
        for (week in weeks) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                for (date in week) {
                    Box(modifier = Modifier.weight(1f).height(height)) {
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

// A cell is 50 dp high with 2 dp between cells, as in the mock-up. Where the screen is too short for that and the panel
// (#146), the cells shrink, at most to the day's number and dots with CellInset around them; a cell lower than 48 dp
// still takes taps in 48 dp, as Compose widens the touch area of anything smaller.
private val CellHeight = 50.dp
private val CellInset = 3.dp
private val CellGap = 2.dp
private val GridPadding = Spacing.Sm
private val WeekdayHeight = 28.dp
private val TodayStroke = 1.dp
private val SelectedStroke = 2.dp

@Composable
private fun DayCell(
    date: LocalDate,
    dots: DayDotsUi?,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val description = dayDescription(date, dots, isToday, isSelected)
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Spacing.BlockCorner)
    // Selected: tinted background and a 2 dp outline. Today: a thin outline and the number in the accent colour, so it
    // differs from selected by more than colour. A day with a workout has its number in medium weight.
    val border =
        when {
            isSelected -> Modifier.border(SelectedStroke, colors.primary, shape)
            isToday -> Modifier.border(TodayStroke, colors.primary, shape)
            else -> Modifier
        }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(if (isSelected) colors.primaryContainer else Color.Transparent)
                .then(border)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .testTag("calendar-day-$date"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs, Alignment.CenterVertically),
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (dots != null) FontWeight.Medium else FontWeight.Normal,
            color = if (isToday) colors.primary else colors.onSurface,
        )
        DayDots(date, dots)
    }
}

/** What TalkBack says of a day: the date, "today", the workout and its categories or "no workout", "selected". */
@Composable
private fun dayDescription(
    date: LocalDate,
    dots: DayDotsUi?,
    isToday: Boolean,
    isSelected: Boolean,
): String {
    val locale = LocalConfiguration.current.locales[0]
    val dateText = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    val workout =
        if (dots == null) {
            stringResource(R.string.calendar_day_no_workout)
        } else {
            stringResource(R.string.calendar_day_workout, dots.categoryNames.joinToString(", "))
        }
    return listOfNotNull(
        dateText,
        stringResource(R.string.calendar_day_today).takeIf { isToday },
        workout,
        stringResource(R.string.calendar_day_selected).takeIf { isSelected },
    ).joinToString(", ")
}

@Composable
private fun DayDots(
    date: LocalDate,
    dots: DayDotsUi?,
) {
    Row(
        modifier = Modifier.heightIn(min = DotSize),
        horizontalArrangement = Arrangement.spacedBy(DotGap),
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
