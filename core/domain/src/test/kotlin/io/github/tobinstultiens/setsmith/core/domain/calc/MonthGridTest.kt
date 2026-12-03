package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class MonthGridTest {
    private fun leadingBlanks(
        month: YearMonth,
        start: WeekStart,
    ) = MonthGrid
        .weeks(month, start)
        .first()
        .takeWhile { it == null }
        .size

    @Test
    fun `the weekdays start with the chosen first day`() {
        assertEquals(
            listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
                DayOfWeek.SATURDAY,
                DayOfWeek.SUNDAY,
            ),
            MonthGrid.weekdays(WeekStart.MONDAY),
        )
        assertEquals(DayOfWeek.SATURDAY, MonthGrid.weekdays(WeekStart.SATURDAY).first())
        assertEquals(DayOfWeek.FRIDAY, MonthGrid.weekdays(WeekStart.SATURDAY).last())
        assertEquals(DayOfWeek.SUNDAY, MonthGrid.weekdays(WeekStart.SUNDAY).first())
        assertEquals(DayOfWeek.SATURDAY, MonthGrid.weekdays(WeekStart.SUNDAY).last())
    }

    @Test
    fun `a month starting on each weekday has the right number of leading blanks for all three week starts`() {
        // 2026: June starts on a Monday, September on a Tuesday, April on a Wednesday, January on a Thursday,
        // May on a Friday, August on a Saturday and February on a Sunday.
        val firstOfMonth =
            mapOf(
                DayOfWeek.MONDAY to YearMonth.of(2026, 6),
                DayOfWeek.TUESDAY to YearMonth.of(2026, 9),
                DayOfWeek.WEDNESDAY to YearMonth.of(2026, 4),
                DayOfWeek.THURSDAY to YearMonth.of(2026, 1),
                DayOfWeek.FRIDAY to YearMonth.of(2026, 5),
                DayOfWeek.SATURDAY to YearMonth.of(2026, 8),
                DayOfWeek.SUNDAY to YearMonth.of(2026, 2),
            )
        val expected =
            mapOf(
                WeekStart.MONDAY to listOf(0, 1, 2, 3, 4, 5, 6),
                WeekStart.SATURDAY to listOf(2, 3, 4, 5, 6, 0, 1),
                WeekStart.SUNDAY to listOf(1, 2, 3, 4, 5, 6, 0),
            )
        for ((start, blanks) in expected) {
            for ((index, weekday) in DayOfWeek.entries.withIndex()) {
                val month = firstOfMonth.getValue(weekday)
                assertEquals("$month with $start", blanks[index], leadingBlanks(month, start))
            }
        }
    }

    @Test
    fun `every week has seven entries and the days of the month appear once in order`() {
        for (start in WeekStart.entries) {
            for (month in generateSequence(YearMonth.of(2023, 12)) { it.plusMonths(1) }.take(50)) {
                val weeks = MonthGrid.weeks(month, start)
                assertEquals(true, weeks.all { it.size == 7 })
                assertEquals(true, weeks.size in 4..6)
                assertEquals((1..month.lengthOfMonth()).map { month.atDay(it) }, weeks.flatten().filterNotNull())
                // The first day sits in the column its weekday has relative to the week start.
                val column = weeks.first().indexOfFirst { it != null }
                assertEquals(MonthGrid.weekdays(start).indexOf(month.atDay(1).dayOfWeek), column)
            }
        }
    }

    @Test
    fun `february of a leap year has 29 days and of a normal year 28`() {
        assertEquals(
            29,
            MonthGrid
                .weeks(YearMonth.of(2028, 2), WeekStart.MONDAY)
                .flatten()
                .filterNotNull()
                .size,
        )
        assertEquals(
            28,
            MonthGrid
                .weeks(YearMonth.of(2026, 2), WeekStart.MONDAY)
                .flatten()
                .filterNotNull()
                .size,
        )
        // A February of 28 days that starts on the first day of the week fits exactly four weeks (1 Feb 2027 is a Monday).
        assertEquals(4, MonthGrid.weeks(YearMonth.of(2027, 2), WeekStart.MONDAY).size)
        // 1 Feb 2026 is a Sunday: with Monday weeks it needs a fifth week, with Sunday weeks it fits four.
        assertEquals(5, MonthGrid.weeks(YearMonth.of(2026, 2), WeekStart.MONDAY).size)
        assertEquals(4, MonthGrid.weeks(YearMonth.of(2026, 2), WeekStart.SUNDAY).size)
        // 29 February 2028 is a Tuesday.
        val lastWeek = MonthGrid.weeks(YearMonth.of(2028, 2), WeekStart.MONDAY).last()
        assertEquals(LocalDate.of(2028, 2, 29), lastWeek[1])
    }

    @Test
    fun `a leap february starting on the first weekday needs a fifth week for the 29th`() {
        // 1 Feb 2016 was a Monday.
        val weeks = MonthGrid.weeks(YearMonth.of(2016, 2), WeekStart.MONDAY)
        assertEquals(5, weeks.size)
        assertEquals(LocalDate.of(2016, 2, 29), weeks.last().first())
        assertNull(weeks.last()[1])
    }

    @Test
    fun `december and january at a year boundary stay inside their own month`() {
        val december = MonthGrid.weeks(YearMonth.of(2026, 12), WeekStart.MONDAY)
        assertEquals(LocalDate.of(2026, 12, 31), december.flatten().filterNotNull().last())
        assertEquals(false, december.flatten().filterNotNull().any { it.year != 2026 })
        val january = MonthGrid.weeks(YearMonth.of(2027, 1), WeekStart.SUNDAY)
        // 1 Jan 2027 is a Friday: five blanks with Sunday weeks.
        assertEquals(5, january.first().takeWhile { it == null }.size)
        assertEquals(LocalDate.of(2027, 1, 1), january.first()[5])
    }
}
