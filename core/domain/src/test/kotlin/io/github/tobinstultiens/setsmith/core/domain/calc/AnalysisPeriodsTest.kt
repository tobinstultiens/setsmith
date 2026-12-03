package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureAnalysis
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Stepping through and drilling into the periods of the analysis (PRG-06). */
class AnalysisPeriodsTest {
    private fun date(
        year: Int,
        month: Int,
        day: Int,
    ) = LocalDate.of(year, month, day)

    @Test
    fun `stepping moves a week, a month or a year`() {
        val day = date(2026, 3, 31)
        assertEquals(date(2026, 4, 7), AnalysisPeriods.step(StatisticsPeriodKind.WEEK, day, 1))
        assertEquals(date(2026, 2, 28), AnalysisPeriods.step(StatisticsPeriodKind.MONTH, day, -1))
        assertEquals(date(2027, 3, 31), AnalysisPeriods.step(StatisticsPeriodKind.YEAR, day, 1))
        assertEquals(day, AnalysisPeriods.step(StatisticsPeriodKind.CUSTOM, day, 1))
    }

    @Test
    fun `the next period is offered until it would begin after today`() {
        val today = date(2026, 12, 3)
        assertTrue(AnalysisPeriods.hasNext(StatisticsPeriodKind.MONTH, date(2026, 11, 20), WeekStart.MONDAY, today))
        assertFalse(AnalysisPeriods.hasNext(StatisticsPeriodKind.MONTH, date(2026, 12, 1), WeekStart.MONDAY, today))
        assertTrue(AnalysisPeriods.hasNext(StatisticsPeriodKind.YEAR, date(2025, 6, 1), WeekStart.MONDAY, today))
        assertFalse(AnalysisPeriods.hasNext(StatisticsPeriodKind.YEAR, today, WeekStart.MONDAY, today))
        // Monday 30 November to Sunday 6 December holds today.
        assertFalse(AnalysisPeriods.hasNext(StatisticsPeriodKind.WEEK, today, WeekStart.MONDAY, today))
        assertTrue(AnalysisPeriods.hasNext(StatisticsPeriodKind.WEEK, date(2026, 11, 29), WeekStart.MONDAY, today))
        assertFalse(AnalysisPeriods.hasNext(StatisticsPeriodKind.CUSTOM, date(2020, 1, 1), WeekStart.MONDAY, today))
    }

    @Test
    fun `a year drills into its twelve months, each whole`() {
        val months = AnalysisPeriods.children(StatisticsPeriodKind.YEAR, date(2028, 5, 9), WeekStart.MONDAY)
        assertEquals(12, months.size)
        assertTrue(months.all { it.kind == StatisticsPeriodKind.MONTH })
        assertEquals(DateSpan(date(2028, 1, 1), date(2028, 1, 31)), months.first().span)
        assertEquals(DateSpan(date(2028, 2, 1), date(2028, 2, 29)), months[1].span)
        assertEquals(DateSpan(date(2028, 12, 1), date(2028, 12, 31)), months.last().span)
        assertEquals(months.map { it.span.start }, months.map { it.anchor })
    }

    @Test
    fun `a month drills into every week that has a day in it, whole weeks that may start in the month before`() {
        val weeks = AnalysisPeriods.children(StatisticsPeriodKind.MONTH, date(2026, 8, 15), WeekStart.MONDAY)
        assertEquals(FixtureAnalysis.augustWeeks.map { it.first }, weeks.map { it.span })
        assertTrue(weeks.all { it.kind == StatisticsPeriodKind.WEEK })
        assertTrue(weeks.all { it.anchor == it.span.start })
        // Sunday as the first day: 26 July to 1 August is the first, 30 August to 5 September the last.
        val sundays = AnalysisPeriods.children(StatisticsPeriodKind.MONTH, date(2026, 8, 15), WeekStart.SUNDAY)
        assertEquals(DateSpan(date(2026, 7, 26), date(2026, 8, 1)), sundays.first().span)
        assertEquals(DateSpan(date(2026, 8, 30), date(2026, 9, 5)), sundays.last().span)
    }

    @Test
    fun `a week and a custom range have nothing to drill into`() {
        assertTrue(AnalysisPeriods.children(StatisticsPeriodKind.WEEK, date(2026, 8, 15), WeekStart.MONDAY).isEmpty())
        assertTrue(AnalysisPeriods.children(StatisticsPeriodKind.CUSTOM, date(2026, 8, 15), WeekStart.MONDAY).isEmpty())
    }

    @Test
    fun `the weeks of a month hold the figures of the fixture`() {
        val weeks = AnalysisPeriods.children(StatisticsPeriodKind.MONTH, date(2026, 8, 15), WeekStart.MONDAY)
        weeks.zip(FixtureAnalysis.augustWeeks).forEach { (week, expected) ->
            val figures =
                WorkoutBreakdowns.figuresOf(
                    FixtureDataset.sets,
                    FixtureDataset.exercises,
                    week.span,
                    AnalysisFilter.None,
                )
            assertEquals("${week.span}: workouts", expected.second.workouts, figures.workouts)
            assertEquals("${week.span}: sets", expected.second.sets, figures.sets)
            assertEquals("${week.span}: reps", expected.second.reps, figures.reps)
            assertEquals("${week.span}: volume", expected.second.volumeKg, figures.volumeKg, 1e-9)
        }
    }

    @Test
    fun `the months of a year hold the figures of the fixture`() {
        val months = AnalysisPeriods.children(StatisticsPeriodKind.YEAR, date(2026, 1, 1), WeekStart.MONDAY)
        months.zip(FixtureAnalysis.months2026).forEach { (month, expected) ->
            val figures =
                WorkoutBreakdowns.figuresOf(
                    FixtureDataset.sets,
                    FixtureDataset.exercises,
                    month.span,
                    AnalysisFilter.None,
                )
            assertEquals("${month.span}: workouts", expected.workouts, figures.workouts)
            assertEquals("${month.span}: sets", expected.sets, figures.sets)
            assertEquals("${month.span}: volume", expected.volumeKg, figures.volumeKg, 1e-9)
        }
    }

    @Test
    fun `reading a month with its weeks reaches into the months around it`() {
        val month = StatisticsPeriods.span(StatisticsPeriodKind.MONTH, date(2026, 8, 15), WeekStart.MONDAY)
        val weeks = AnalysisPeriods.children(StatisticsPeriodKind.MONTH, date(2026, 8, 15), WeekStart.MONDAY)
        assertEquals(DateSpan(date(2026, 7, 27), date(2026, 9, 6)), AnalysisPeriods.readSpan(month, weeks))
        assertEquals(month, AnalysisPeriods.readSpan(month, emptyList()))
    }

    @Test
    fun `an open side is closed for reading`() {
        assertEquals(
            AnalysisPeriods.earliest to date(2026, 1, 1),
            AnalysisPeriods.closed(DateSpan(null, date(2026, 1, 1))),
        )
        assertEquals(
            date(2026, 1, 1) to AnalysisPeriods.latest,
            AnalysisPeriods.closed(DateSpan(date(2026, 1, 1), null)),
        )
    }

    @Test
    fun `the years offered are those with a workout plus this and last year, newest first`() {
        val today = date(2026, 12, 3)
        assertEquals(listOf(2026, 2025), AnalysisPeriods.yearsToOffer(emptyList(), today))
        assertEquals(
            listOf(2026, 2025, 2023, 2021),
            AnalysisPeriods.yearsToOffer(listOf(date(2021, 5, 1), date(2023, 1, 1), date(2023, 7, 7)), today),
        )
        assertEquals(listOf(2025, 2026), AnalysisPeriods.defaultYears(today))
    }

    @Test
    fun `a year is ticked and unticked, but one stays and no more than four are shown`() {
        assertEquals(listOf(2024, 2025, 2026), AnalysisPeriods.toggleYear(listOf(2025, 2026), 2024))
        assertEquals(listOf(2026), AnalysisPeriods.toggleYear(listOf(2025, 2026), 2025))
        assertEquals(listOf(2026), AnalysisPeriods.toggleYear(listOf(2026), 2026))
        val four = listOf(2023, 2024, 2025, 2026)
        assertEquals(four, AnalysisPeriods.toggleYear(four, 2022))
        assertEquals(listOf(2023, 2025, 2026), AnalysisPeriods.toggleYear(four, 2024))
    }
}
