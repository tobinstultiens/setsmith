package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** The rules of the workout timer (LOG-10): duration, elapsed time and the automatic start and stop. */
class WorkoutTimeRulesTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val amsterdam = ZoneId.of("Europe/Amsterdam")

    private fun point(
        iso: String,
        offsetHours: Int = 0,
    ) = TimePoint(Instant.parse(iso), ZoneOffset.ofHours(offsetHours))

    private fun record(
        start: String,
        end: String? = null,
        date: LocalDate = today,
    ) = WorkoutTime(date, point(start), end?.let { point(it) })

    @Test
    fun `the duration is end minus start, and a running timer has none`() {
        val finished = record("2026-12-02T18:00:00Z", "2026-12-02T19:15:30Z")

        assertEquals(Duration.ofMinutes(75).plusSeconds(30), WorkoutTimeRules.duration(finished))
        assertNull(WorkoutTimeRules.duration(record("2026-12-02T18:00:00Z")))
    }

    @Test
    fun `a workout past midnight keeps its day and counts the time across midnight`() {
        val lateNight = record("2026-12-02T23:30:00Z", "2026-12-03T00:45:00Z")

        assertEquals(Duration.ofMinutes(75), WorkoutTimeRules.duration(lateNight))
        assertEquals(
            listOf(WorkoutDuration(today, Duration.ofMinutes(75))),
            WorkoutTimeRules.durations(listOf(lateNight)),
        )
    }

    @Test
    fun `a time zone change during the workout does not change the duration`() {
        // Started at 18:00 in Amsterdam (UTC+1), stopped at 19:00 London time (UTC+0): two hours, not one.
        val travelled =
            WorkoutTime(today, point("2026-12-02T17:00:00Z", 1), point("2026-12-02T19:00:00Z", 0))

        assertEquals(Duration.ofHours(2), WorkoutTimeRules.duration(travelled))
        assertEquals(LocalDateTime.of(2026, 12, 2, 18, 0), travelled.start.localDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 2, 19, 0), travelled.end?.localDateTime)
    }

    @Test
    fun `spring forward during the workout - one hour of wall clock that took one hour is one hour`() {
        // Amsterdam, 29 March 2026: 02:00 becomes 03:00. Started 01:30 (UTC+1), stopped 03:30 (UTC+2).
        val clock = MutableClock(Instant.parse("2026-03-29T00:30:00Z"), amsterdam)
        val start = TimePoint.now(clock)
        clock.instant = Instant.parse("2026-03-29T01:30:00Z")
        val time = WorkoutTime(LocalDate.of(2026, 3, 29), start, TimePoint.now(clock))

        assertEquals(LocalDateTime.of(2026, 3, 29, 1, 30), time.start.localDateTime)
        assertEquals(LocalDateTime.of(2026, 3, 29, 3, 30), time.end?.localDateTime)
        assertEquals(Duration.ofHours(1), WorkoutTimeRules.duration(time))
    }

    @Test
    fun `fall back during the workout - two hours of wall clock that took three hours is three hours`() {
        // Amsterdam, 25 October 2026: 03:00 becomes 02:00. Started 01:30 (UTC+2), stopped 03:30 (UTC+1).
        val clock = MutableClock(Instant.parse("2026-10-24T23:30:00Z"), amsterdam)
        val start = TimePoint.now(clock)
        clock.instant = Instant.parse("2026-10-25T02:30:00Z")
        val time = WorkoutTime(LocalDate.of(2026, 10, 25), start, TimePoint.now(clock))

        assertEquals(LocalDateTime.of(2026, 10, 25, 1, 30), time.start.localDateTime)
        assertEquals(LocalDateTime.of(2026, 10, 25, 3, 30), time.end?.localDateTime)
        assertEquals(Duration.ofHours(3), WorkoutTimeRules.duration(time))
    }

    @Test
    fun `a clock set back while the timer ran gives zero, never a negative duration`() {
        val backwards = record("2026-12-02T18:00:00Z", "2026-12-02T17:50:00Z")

        assertEquals(Duration.ZERO, WorkoutTimeRules.duration(backwards))
        assertEquals(
            Duration.ZERO,
            WorkoutTimeRules.elapsed(record("2026-12-02T18:00:00Z"), Instant.parse("2026-12-02T17:00:00Z")),
        )
    }

    @Test
    fun `elapsed is now minus the stored start while running, and the duration once stopped`() {
        val running = record("2026-12-02T18:00:00Z")
        val finished = record("2026-12-02T18:00:00Z", "2026-12-02T18:40:00Z")
        val later = Instant.parse("2026-12-02T21:00:00Z")

        assertEquals(Duration.ofMinutes(65), WorkoutTimeRules.elapsed(running, Instant.parse("2026-12-02T19:05:00Z")))
        assertEquals(Duration.ofHours(3), WorkoutTimeRules.elapsed(running, later))
        assertEquals(Duration.ofMinutes(40), WorkoutTimeRules.elapsed(finished, later))
    }

    @Test
    fun `durations skip running timers and are sorted by date`() {
        val times =
            listOf(
                record("2026-12-02T18:00:00Z", "2026-12-02T19:00:00Z"),
                record("2026-11-30T18:00:00Z", "2026-11-30T18:30:00Z", LocalDate.of(2026, 11, 30)),
                record("2026-12-03T18:00:00Z", date = LocalDate.of(2026, 12, 3)),
            )

        assertEquals(
            listOf(
                WorkoutDuration(LocalDate.of(2026, 11, 30), Duration.ofMinutes(30)),
                WorkoutDuration(today, Duration.ofHours(1)),
            ),
            WorkoutTimeRules.durations(times),
        )
    }

    private val firstSet = WorkoutSet(id = 7, exerciseId = 1, date = today)

    private fun autoStarts(
        enabled: Boolean = true,
        origin: SetOrigin = SetOrigin.LOGGED,
        saved: WorkoutSet = firstSet,
        setsOfToday: List<WorkoutSet> = listOf(firstSet),
        todayRecord: WorkoutTime? = null,
        running: List<WorkoutTime> = emptyList(),
    ) = WorkoutTimeRules.autoStarts(enabled, origin, saved, today, setsOfToday, todayRecord, running)

    @Test
    fun `auto-start - the first set logged today starts the timer`() {
        assertTrue(autoStarts())
    }

    @Test
    fun `auto-start - each condition that keeps the timer from starting`() {
        val yesterday = today.minusDays(1)
        assertFalse("option off", autoStarts(enabled = false))
        assertFalse("copied set", autoStarts(origin = SetOrigin.COPIED))
        assertFalse(
            "set of another day",
            autoStarts(saved = firstSet.copy(date = yesterday), setsOfToday = emptyList()),
        )
        assertFalse(
            "not the first set of today",
            autoStarts(setsOfToday = listOf(firstSet.copy(id = 3), firstSet)),
        )
        assertFalse(
            "today already has a time",
            autoStarts(todayRecord = record("2026-12-02T08:00:00Z", "2026-12-02T09:00:00Z")),
        )
        assertFalse("today's timer runs", autoStarts(todayRecord = record("2026-12-02T08:00:00Z")))
        assertFalse(
            "another day's timer runs",
            autoStarts(running = listOf(record("2026-12-01T20:00:00Z", date = yesterday))),
        )
    }

    private val running = record("2026-12-02T18:00:00Z")

    private fun autoStops(
        enabled: Boolean = true,
        markSetsComplete: Boolean = true,
        isCompleted: Boolean = true,
        date: LocalDate = today,
        setsOfToday: List<WorkoutSet> =
            listOf(firstSet.copy(isCompleted = true), firstSet.copy(id = 8, isCompleted = true)),
        todayRecord: WorkoutTime? = running,
    ) = WorkoutTimeRules.autoStops(enabled, markSetsComplete, isCompleted, date, today, setsOfToday, todayRecord)

    @Test
    fun `auto-stop - ticking the last open set of today stops the running timer`() {
        assertTrue(autoStops())
    }

    @Test
    fun `auto-stop - each condition that keeps the timer running`() {
        assertFalse("option off", autoStops(enabled = false))
        assertFalse("Mark sets complete off", autoStops(markSetsComplete = false))
        assertFalse("an untick", autoStops(isCompleted = false))
        assertFalse("a set of another day", autoStops(date = today.minusDays(1)))
        assertFalse(
            "a set of today still open",
            autoStops(setsOfToday = listOf(firstSet.copy(isCompleted = true), firstSet.copy(id = 8))),
        )
        assertFalse("no sets today", autoStops(setsOfToday = emptyList()))
        assertFalse("no timer today", autoStops(todayRecord = null))
        assertFalse(
            "timer already stopped",
            autoStops(todayRecord = record("2026-12-02T18:00:00Z", "2026-12-02T19:00:00Z")),
        )
    }

    @Test
    fun `auto-stop - a routine day keeps the timer running while a planned set is left`() {
        // EFF-06: planned set 1 was ticked (made done and ticked), sets 2 and 3 are still planned.
        val routineDay =
            listOf(
                firstSet.copy(isCompleted = true),
                firstSet.copy(id = 8, isPlanned = true),
                firstSet.copy(id = 9, isPlanned = true),
            )
        assertFalse("planned sets left", autoStops(setsOfToday = routineDay))
        // Of another exercise too: the workout, not the exercise, is what stops the timer.
        assertFalse(
            "a planned set of another exercise",
            autoStops(
                setsOfToday =
                    listOf(
                        firstSet.copy(isCompleted = true),
                        firstSet.copy(id = 8, exerciseId = 99, isPlanned = true),
                    ),
            ),
        )
        val allDone = routineDay.map { it.copy(isPlanned = false, isCompleted = true) }
        assertTrue("the last one ticked", autoStops(setsOfToday = allDone))
    }

    @Test
    fun `resume keeps the start and drops the end, restart replaces both`() {
        val finished = record("2026-12-02T18:00:00Z", "2026-12-02T19:00:00Z")
        val now = point("2026-12-02T20:00:00Z")

        assertEquals(record("2026-12-02T18:00:00Z"), WorkoutTimeRules.resumed(finished))
        assertEquals(WorkoutTime(today, now), WorkoutTimeRules.restarted(finished, now))
    }

    @Test
    fun `a move keeps the target's time if it has one, else takes the moved one along unchanged`() {
        val to = today.plusDays(2)
        val moved = record("2026-12-02T18:00:00Z", "2026-12-02T19:00:00Z")
        val target = record("2026-12-04T07:00:00Z", "2026-12-04T08:00:00Z", to)

        assertEquals(moved.copy(date = to), WorkoutTimeRules.afterMove(moved, null, to))
        assertEquals(target, WorkoutTimeRules.afterMove(moved, target, to))
        assertEquals(target, WorkoutTimeRules.afterMove(null, target, to))
        assertNull(WorkoutTimeRules.afterMove(null, null, to))
        assertTrue(WorkoutTimeRules.dropsMovedRecord(moved, target))
        assertFalse(WorkoutTimeRules.dropsMovedRecord(moved, null))
        assertFalse(WorkoutTimeRules.dropsMovedRecord(null, target))
    }

    @Test
    fun `a stored moment is kept to the millisecond with the offset of the clock's zone then`() {
        val clock = MutableClock(Instant.parse("2026-07-01T10:00:00.123456Z"), amsterdam)

        assertEquals(point("2026-07-01T10:00:00.123Z", 2), TimePoint.now(clock))
        clock.timeZone = ZoneId.of("America/New_York")
        assertEquals(point("2026-07-01T10:00:00.123Z", -4), TimePoint.now(clock))
    }
}
