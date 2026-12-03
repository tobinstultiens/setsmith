package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind.ALL_TIME
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind.CUSTOM
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind.MONTH
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind.WEEK
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind.WORKOUT
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind.YEAR
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** The period rules of the exercise statistics (PRG-04): which dates each period covers. */
class StatisticsPeriodsTest {
    private fun span(
        kind: StatisticsPeriodKind,
        day: LocalDate,
        weekStart: WeekStart = WeekStart.MONDAY,
        custom: DateSpan = DateSpan.Unbounded,
    ) = StatisticsPeriods.span(kind, day, weekStart, custom)

    private fun date(
        year: Int,
        month: Int,
        day: Int,
    ) = LocalDate.of(year, month, day)

    @Test
    fun `this workout is the day itself`() {
        val day = date(2026, 9, 1)
        assertEquals(DateSpan(day, day), span(WORKOUT, day))
    }

    @Test
    fun `a week always has seven days, starts on the chosen day and contains the day, for every day and start`() {
        var day = date(2026, 12, 20)
        repeat(DAYS_CHECKED) {
            for (weekStart in WeekStart.entries) {
                val week = span(WEEK, day, weekStart)
                assertEquals("$day $weekStart", weekStart.firstDay, week.start!!.dayOfWeek)
                assertEquals("$day $weekStart", week.start!!.plusDays(6), week.end)
                assertTrue("$day $weekStart", day in week)
            }
            day = day.plusDays(1)
        }
    }

    @Test
    fun `Tuesday 1 September 2026 is in three different weeks under the three week starts`() {
        val day = date(2026, 9, 1)
        assertEquals(DayOfWeek.TUESDAY, day.dayOfWeek)
        assertEquals(DateSpan(date(2026, 8, 31), date(2026, 9, 6)), span(WEEK, day, WeekStart.MONDAY))
        assertEquals(DateSpan(date(2026, 8, 30), date(2026, 9, 5)), span(WEEK, day, WeekStart.SUNDAY))
        assertEquals(DateSpan(date(2026, 8, 29), date(2026, 9, 4)), span(WEEK, day, WeekStart.SATURDAY))
    }

    @Test
    fun `the first day of a week is in its own week and the day before is in the previous one`() {
        // Monday 31 August 2026.
        val monday = date(2026, 8, 31)
        assertEquals(monday, span(WEEK, monday, WeekStart.MONDAY).start)
        assertEquals(monday.minusDays(7), span(WEEK, monday.minusDays(1), WeekStart.MONDAY).start)
        // Sunday 6 September is the last day of the Monday week; Sunday starts a new week for the Sunday start.
        val sunday = date(2026, 9, 6)
        assertEquals(sunday, span(WEEK, sunday, WeekStart.MONDAY).end)
        assertEquals(sunday, span(WEEK, sunday, WeekStart.SUNDAY).start)
        assertEquals(date(2026, 9, 12), span(WEEK, sunday, WeekStart.SUNDAY).end)
    }

    @Test
    fun `a week crosses the end of a year`() {
        // Thursday 31 December 2026: the Monday week runs to Sunday 3 January 2027.
        val day = date(2026, 12, 31)
        assertEquals(DateSpan(date(2026, 12, 28), date(2027, 1, 3)), span(WEEK, day, WeekStart.MONDAY))
        assertEquals(DateSpan(date(2026, 12, 27), date(2027, 1, 2)), span(WEEK, day, WeekStart.SUNDAY))
        assertEquals(DateSpan(date(2026, 12, 26), date(2027, 1, 1)), span(WEEK, day, WeekStart.SATURDAY))
    }

    @Test
    fun `a month runs from its first to its last day`() {
        assertEquals(DateSpan(date(2026, 9, 1), date(2026, 9, 30)), span(MONTH, date(2026, 9, 17)))
        assertEquals(DateSpan(date(2026, 1, 1), date(2026, 1, 31)), span(MONTH, date(2026, 1, 1)))
        assertEquals(DateSpan(date(2026, 12, 1), date(2026, 12, 31)), span(MONTH, date(2026, 12, 31)))
        assertEquals(DateSpan(date(2026, 2, 1), date(2026, 2, 28)), span(MONTH, date(2026, 2, 28)))
    }

    @Test
    fun `February has a leap day in a leap year only`() {
        assertEquals(DateSpan(date(2028, 2, 1), date(2028, 2, 29)), span(MONTH, date(2028, 2, 29)))
        assertEquals(DateSpan(date(2028, 2, 1), date(2028, 2, 29)), span(MONTH, date(2028, 2, 1)))
        assertEquals(DateSpan(date(2100, 2, 1), date(2100, 2, 28)), span(MONTH, date(2100, 2, 10)))
        assertEquals(DateSpan(date(2000, 2, 1), date(2000, 2, 29)), span(MONTH, date(2000, 2, 10)))
    }

    @Test
    fun `a week that holds the leap day`() {
        // Tuesday 29 February 2028.
        assertEquals(
            DateSpan(date(2028, 2, 28), date(2028, 3, 5)),
            span(WEEK, date(2028, 2, 29), WeekStart.MONDAY),
        )
        assertEquals(
            DateSpan(date(2028, 2, 26), date(2028, 3, 3)),
            span(WEEK, date(2028, 3, 1), WeekStart.SATURDAY),
        )
    }

    @Test
    fun `a year runs from 1 January to 31 December, in a leap year too`() {
        assertEquals(DateSpan(date(2026, 1, 1), date(2026, 12, 31)), span(YEAR, date(2026, 6, 15)))
        assertEquals(DateSpan(date(2026, 1, 1), date(2026, 12, 31)), span(YEAR, date(2026, 1, 1)))
        assertEquals(DateSpan(date(2026, 1, 1), date(2026, 12, 31)), span(YEAR, date(2026, 12, 31)))
        assertEquals(DateSpan(date(2028, 1, 1), date(2028, 12, 31)), span(YEAR, date(2028, 2, 29)))
    }

    @Test
    fun `all time has no limit and a custom range is the range given`() {
        val day = date(2026, 9, 1)
        assertEquals(DateSpan(null, null), span(ALL_TIME, day))
        assertTrue(date(1970, 1, 1) in span(ALL_TIME, day))
        assertTrue(date(2999, 12, 31) in span(ALL_TIME, day))
        val custom = DateSpan(date(2026, 8, 30), date(2026, 8, 31))
        assertEquals(custom, span(CUSTOM, day, custom = custom))
    }

    @Test
    fun `a span includes both of its ends and nothing outside them`() {
        val span = DateSpan(date(2026, 8, 30), date(2026, 8, 31))
        assertFalse(date(2026, 8, 29) in span)
        assertTrue(date(2026, 8, 30) in span)
        assertTrue(date(2026, 8, 31) in span)
        assertFalse(date(2026, 9, 1) in span)
    }

    @Test
    fun `a range of one day holds that day, a range with an open side has no limit there`() {
        val day = date(2026, 8, 30)
        assertTrue(day in DateSpan(day, day))
        assertFalse(day.plusDays(1) in DateSpan(day, day))
        assertTrue(date(1999, 1, 1) in DateSpan(null, day))
        assertFalse(day.plusDays(1) in DateSpan(null, day))
        assertTrue(date(2999, 1, 1) in DateSpan(day, null))
        assertFalse(day.minusDays(1) in DateSpan(day, null))
    }

    @Test
    fun `a range that starts after it ends is inverted and holds no date`() {
        val inverted = DateSpan(date(2026, 8, 31), date(2026, 8, 30))
        assertTrue(inverted.isInverted)
        for (day in listOf(date(2026, 8, 29), date(2026, 8, 30), date(2026, 8, 31), date(2026, 9, 1))) {
            assertFalse("$day", day in inverted)
        }
        assertFalse(DateSpan(date(2026, 8, 30), date(2026, 8, 30)).isInverted)
        assertFalse(DateSpan(null, date(2026, 8, 30)).isInverted)
    }

    @Test
    fun `a span keeps only the sets dated inside it`() {
        fun set(
            id: Long,
            day: LocalDate,
        ) = WorkoutSet(id = id, exerciseId = 1, date = day, reps = 1)
        val sets = (28..31).mapIndexed { i, d -> set(i + 1L, date(2026, 8, d)) } + set(5, date(2026, 9, 1))
        val kept = DateSpan(date(2026, 8, 29), date(2026, 8, 31)).filter(sets)
        assertEquals(listOf(2L, 3L, 4L), kept.map { it.id })
    }

    private companion object {
        const val DAYS_CHECKED = 800
    }
}
