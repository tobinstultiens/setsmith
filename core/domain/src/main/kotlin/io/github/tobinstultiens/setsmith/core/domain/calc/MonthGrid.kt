package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** The layout of a month as weeks, for the calendar's month view. */
object MonthGrid {
    const val DAYS_PER_WEEK = 7

    /** The seven weekdays in the order a week shows them, starting with the first day of [weekStart]. */
    fun weekdays(weekStart: WeekStart): List<DayOfWeek> = List(DAYS_PER_WEEK) { weekStart.firstDay.plus(it.toLong()) }

    /**
     * The weeks of [month], each with seven entries. A day of a neighbouring month is null (the view hides those),
     * so the first week has as many leading nulls as the month's first day is away from the start of the week,
     * and the last week is padded the same way. A month has between four and six weeks.
     */
    fun weeks(
        month: YearMonth,
        weekStart: WeekStart,
    ): List<List<LocalDate?>> {
        val leading = Math.floorMod(month.atDay(1).dayOfWeek.value - weekStart.firstDay.value, DAYS_PER_WEEK)
        val cells = List<LocalDate?>(leading) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        return cells.chunked(DAYS_PER_WEEK).map { week -> week + List(DAYS_PER_WEEK - week.size) { null } }
    }
}
