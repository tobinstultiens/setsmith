package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureAnalysis
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The duration series of the analysis (PRG-06): one point per finished workout time and their average. */
class WorkoutDurationSeriesTest {
    private val all = DateSpan.Unbounded

    private fun duration(
        day: Int,
        seconds: Long,
    ) = WorkoutDuration(LocalDate.of(2026, 8, day), Duration.ofSeconds(seconds))

    @Test
    fun `the fixture times give five points and an average of 66 minutes`() {
        val series = WorkoutDurationSeries.of(FixtureAnalysis.durations, all)!!
        assertEquals(
            listOf(3600L, 4500L, 2700L, 5400L, 3600L),
            series.points.map { it.seconds },
        )
        assertEquals(FixtureAnalysis.durations.map { it.date }, series.points.map { it.date })
        assertEquals(FixtureAnalysis.DURATIONS_AVERAGE_SECONDS, series.averageSeconds)
    }

    @Test
    fun `only the days inside the range count, also for the average`() {
        val august = DateSpan(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31))
        val series = WorkoutDurationSeries.of(FixtureAnalysis.durations, august)!!
        // 60, 75 and 45 minutes: 10800 seconds over three days.
        assertEquals(3, series.points.size)
        assertEquals(3600L, series.averageSeconds)
        val onlyOne = DateSpan(LocalDate.of(2026, 9, 7), LocalDate.of(2026, 9, 7))
        assertEquals(5400L, WorkoutDurationSeries.of(FixtureAnalysis.durations, onlyOne)!!.averageSeconds)
    }

    @Test
    fun `the average is rounded half up to a whole second`() {
        // 100 and 101 seconds: 100.5 is 101. 1, 1 and 2: 1.33 is 1. 1, 2 and 2: 1.67 is 2.
        assertEquals(101L, WorkoutDurationSeries.of(listOf(duration(1, 100), duration(2, 101)), all)!!.averageSeconds)
        assertEquals(
            1L,
            WorkoutDurationSeries.of(listOf(duration(1, 1), duration(2, 1), duration(3, 2)), all)!!.averageSeconds,
        )
        assertEquals(
            2L,
            WorkoutDurationSeries.of(listOf(duration(1, 1), duration(2, 2), duration(3, 2)), all)!!.averageSeconds,
        )
    }

    @Test
    fun `points are in date order whatever the order given and a zero duration is a point`() {
        val series = WorkoutDurationSeries.of(listOf(duration(9, 600), duration(2, 0), duration(5, 300)), all)!!
        assertEquals(listOf(2, 5, 9), series.points.map { it.date.dayOfMonth })
        assertEquals(300L, series.averageSeconds)
    }

    @Test
    fun `no time in the range is an empty state`() {
        assertNull(WorkoutDurationSeries.of(emptyList(), all))
        val before = DateSpan(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31))
        assertNull(WorkoutDurationSeries.of(FixtureAnalysis.durations, before))
        val inverted = DateSpan(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 8, 1))
        assertNull(WorkoutDurationSeries.of(FixtureAnalysis.durations, inverted))
    }

    @Test
    fun `a running timer has no duration and so no point`() {
        val start = TimePoint(Instant.parse("2026-08-20T10:00:00Z"), ZoneOffset.UTC)
        val finished =
            WorkoutTime(
                LocalDate.of(2026, 8, 3),
                start,
                TimePoint(Instant.parse("2026-08-20T11:00:00Z"), ZoneOffset.UTC),
            )
        val running = WorkoutTime(LocalDate.of(2026, 8, 20), start)
        val durations = WorkoutTimeRules.durations(listOf(running, finished))
        val series = WorkoutDurationSeries.of(durations, all)
        assertNotNull(series)
        assertEquals(1, series!!.points.size)
        assertEquals(3600L, series.averageSeconds)
    }
}
