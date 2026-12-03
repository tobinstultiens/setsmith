package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Entering or correcting a day's workout time by hand (LOG-10). */
class WorkoutTimeEntryTest {
    private val amsterdam = ZoneId.of("Europe/Amsterdam")
    private val yesterday = LocalDate.of(2026, 12, 1)
    private val now = Instant.parse("2026-12-02T12:00:00Z")

    private fun point(
        iso: String,
        offsetHours: Int = 1,
    ) = TimePoint(Instant.parse(iso), ZoneOffset.ofHours(offsetHours))

    private fun resolve(
        start: String,
        end: String?,
        date: LocalDate = yesterday,
        stored: WorkoutTime? = null,
        zone: ZoneId = amsterdam,
        at: Instant = now,
    ) = WorkoutTimeEntry.resolve(date, LocalTime.parse(start), end?.let(LocalTime::parse), zone, at, stored)

    private fun valid(result: WorkoutTimeEntryResult) = (result as WorkoutTimeEntryResult.Valid).time

    @Test
    fun `times of day are read on the record's day in the device's time zone`() {
        val time = valid(resolve("18:00", "19:30"))

        assertEquals(WorkoutTime(yesterday, point("2026-12-01T17:00:00Z"), point("2026-12-01T18:30:00Z")), time)
        assertEquals(Duration.ofMinutes(90), WorkoutTimeRules.duration(time))
    }

    @Test
    fun `an end before the start is on the next day`() {
        val time = valid(resolve("23:00", "00:30"))

        assertEquals(point("2026-12-01T22:00:00Z"), time.start)
        assertEquals(point("2026-12-01T23:30:00Z"), time.end)
        assertEquals("the record still belongs to the day it started", yesterday, time.date)
    }

    @Test
    fun `an end equal to the start is a duration of zero, not a full day`() {
        assertEquals(Duration.ZERO, WorkoutTimeRules.duration(valid(resolve("18:00", "18:00"))))
    }

    @Test
    fun `more than a day is refused - only possible when the night after falls back an hour`() {
        // Amsterdam, 25 October 2026: 03:00 becomes 02:00, so 03:30 on the 24th (UTC+2) to 03:20 on the 25th (UTC+1)
        // is 23 hours 50 minutes of wall clock and 24 hours 50 minutes of real time.
        val result =
            resolve("03:30", "03:20", date = LocalDate.of(2026, 10, 24), at = Instant.parse("2026-10-26T00:00:00Z"))

        assertEquals(WorkoutTimeEntryResult.Invalid(WorkoutTimeProblem.TOO_LONG), result)
    }

    @Test
    fun `a time the clocks skip in spring is moved forward by the gap`() {
        // Amsterdam, 29 March 2026: 02:00 becomes 03:00, so 02:30 does not exist and is read as 03:30 (UTC+2).
        val time =
            valid(
                resolve("02:30", "04:00", date = LocalDate.of(2026, 3, 29), at = Instant.parse("2026-04-01T00:00:00Z")),
            )

        assertEquals(point("2026-03-29T01:30:00Z", 2), time.start)
        assertEquals(Duration.ofMinutes(30), WorkoutTimeRules.duration(time))
    }

    @Test
    fun `a time that occurs twice in autumn is the earlier one`() {
        // Amsterdam, 25 October 2026: 02:30 occurs at UTC+2 and again at UTC+1; the first is taken.
        val time =
            valid(
                resolve(
                    "02:30",
                    "03:30",
                    date = LocalDate.of(2026, 10, 25),
                    at = Instant.parse("2026-11-01T00:00:00Z"),
                ),
            )

        assertEquals(point("2026-10-25T00:30:00Z", 2), time.start)
        assertEquals("02:30 summer time to 03:30 winter time", Duration.ofHours(2), WorkoutTimeRules.duration(time))
    }

    @Test
    fun `a time left as shown keeps its stored instant and offset, also from another time zone`() {
        // Recorded in New York (UTC-5) at 18:00:20 to 19:00; corrected in Amsterdam, only the end changes.
        val stored = WorkoutTime(yesterday, point("2026-12-01T23:00:20Z", -5), point("2026-12-02T00:00:00Z", -5))

        val time = valid(resolve("18:00", "19:30", stored = stored))

        assertEquals(stored.start, time.start)
        assertEquals("the new end is read in the offset the dialog showed", point("2026-12-02T00:30:00Z", -5), time.end)
        val changedStart = valid(resolve("17:00", "19:00", stored = stored))
        assertEquals(point("2026-12-01T22:00:00Z", -5), changedStart.start)
        assertEquals(stored.end, changedStart.end)
    }

    @Test
    fun `a time recorded in this time zone is read in it, across a daylight-saving change too`() {
        // Recorded 01:00 to 01:30 on 25 October 2026 in Amsterdam (UTC+2); the end corrected to 03:30 is UTC+1.
        val date = LocalDate.of(2026, 10, 25)
        val stored = WorkoutTime(date, point("2026-10-24T23:00:00Z", 2), point("2026-10-24T23:30:00Z", 2))

        val time =
            valid(resolve("01:00", "03:30", date = date, stored = stored, at = Instant.parse("2026-11-01T00:00:00Z")))

        assertEquals(stored.start, time.start)
        assertEquals(point("2026-10-25T02:30:00Z", 1), time.end)
    }

    @Test
    fun `a moved record's start stays on its own day`() {
        // Recorded on 28 November, moved with its workout to 1 December: the times are still read on 28 November.
        val stored = WorkoutTime(yesterday, point("2026-11-28T17:00:00Z"), point("2026-11-28T18:00:00Z"))

        val time = valid(resolve("18:00", "19:15", stored = stored))

        assertEquals(LocalDate.of(2026, 11, 28), WorkoutTimeEntry.startDate(yesterday, stored))
        assertEquals(stored.start, time.start)
        assertEquals(point("2026-11-28T18:15:00Z"), time.end)
    }

    @Test
    fun `an empty end is refused unless a running timer is corrected`() {
        assertEquals(WorkoutTimeEntryResult.Invalid(WorkoutTimeProblem.END_MISSING), resolve("18:00", null))
        val finished = WorkoutTime(yesterday, point("2026-12-01T17:00:00Z"), point("2026-12-01T18:00:00Z"))
        assertEquals(
            WorkoutTimeEntryResult.Invalid(WorkoutTimeProblem.END_MISSING),
            resolve("18:00", null, stored = finished),
        )

        val running = WorkoutTime(LocalDate.of(2026, 12, 2), point("2026-12-02T10:00:00Z"))
        val corrected = valid(resolve("10:30", null, date = LocalDate.of(2026, 12, 2), stored = running))
        assertEquals(WorkoutTime(LocalDate.of(2026, 12, 2), point("2026-12-02T09:30:00Z")), corrected)
    }

    @Test
    fun `a time after now is refused`() {
        val today = LocalDate.of(2026, 12, 2)

        assertEquals(
            WorkoutTimeEntryResult.Invalid(WorkoutTimeProblem.IN_FUTURE),
            resolve("12:00", "14:00", date = today),
        )
        assertEquals(
            WorkoutTimeEntryResult.Invalid(WorkoutTimeProblem.IN_FUTURE),
            resolve("14:00", "15:00", date = today),
        )
        assertEquals(
            "13:00 Amsterdam is now",
            WorkoutTime(today, point("2026-12-02T10:00:00Z"), point("2026-12-02T12:00:00Z")),
            valid(resolve("11:00", "13:00", date = today)),
        )
    }

    @Test
    fun `the dialog shows times to the minute in the offset they were recorded in`() {
        assertEquals(LocalTime.of(18, 0), WorkoutTimeEntry.shown(point("2026-12-01T23:00:59Z", -5)))
    }
}
