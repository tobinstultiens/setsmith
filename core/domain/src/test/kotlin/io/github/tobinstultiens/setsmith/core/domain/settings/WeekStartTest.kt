package io.github.tobinstultiens.setsmith.core.domain.settings

import io.github.tobinstultiens.setsmith.core.domain.calc.MonthGrid
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriods
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class WeekStartTest {
    @Test
    fun `a stored choice wins over the device default`() {
        for (choice in WeekStart.entries) {
            for (device in WeekStart.entries) assertEquals(choice, WeekStart.effective(choice, device))
        }
    }

    @Test
    fun `without a choice the device default is used`() {
        for (device in WeekStart.entries) assertEquals(device, WeekStart.effective(null, device))
    }

    @Test
    fun `every weekday is a week start and maps back to itself`() {
        assertEquals(7, WeekStart.entries.size)
        for (day in DayOfWeek.entries) assertEquals(day, WeekStart.of(day).firstDay)
    }

    @Test
    fun `the calendar header and grid start on the effective day of a Monday, Sunday and Saturday region`() {
        val may = YearMonth.of(2026, 5) // 1 May 2026 is a Friday
        val expectedLeadingBlanks = mapOf(WeekStart.MONDAY to 4, WeekStart.SUNDAY to 5, WeekStart.SATURDAY to 6)
        for ((device, blanks) in expectedLeadingBlanks) {
            val start = WeekStart.effective(null, device)
            assertEquals(device.firstDay, MonthGrid.weekdays(start).first())
            val firstWeek = MonthGrid.weeks(may, start).first()
            assertEquals(blanks, firstWeek.indexOfFirst { it != null })
        }
    }

    @Test
    fun `a week of statistics runs from the effective day across a week boundary`() {
        val saturday = LocalDate.of(2026, 12, 5)
        val spans =
            mapOf(
                WeekStart.MONDAY to LocalDate.of(2026, 11, 30),
                WeekStart.SUNDAY to LocalDate.of(2026, 11, 29),
                WeekStart.SATURDAY to LocalDate.of(2026, 12, 5),
            )
        for ((device, first) in spans) {
            val week = StatisticsPeriods.span(StatisticsPeriodKind.WEEK, saturday, WeekStart.effective(null, device))
            assertEquals(first, week.start)
            assertEquals(first.plusDays(6), week.end)
        }
        // The day after a Saturday-first week's start belongs to the same week; the day before to the one before.
        val sundayNext = LocalDate.of(2026, 12, 6)
        val saturdayFirst = StatisticsPeriods.span(StatisticsPeriodKind.WEEK, sundayNext, WeekStart.SATURDAY)
        assertEquals(saturday, saturdayFirst.start)
        val sundayFirst = StatisticsPeriods.span(StatisticsPeriodKind.WEEK, sundayNext, WeekStart.SUNDAY)
        assertEquals(sundayNext, sundayFirst.start)
    }
}
