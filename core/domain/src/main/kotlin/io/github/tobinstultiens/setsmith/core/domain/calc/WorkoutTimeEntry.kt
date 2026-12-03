package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Why times entered by hand cannot be stored. */
enum class WorkoutTimeProblem {
    /** No end was entered, and the record is not a running timer that may keep running. */
    END_MISSING,

    /** End minus start is longer than [WorkoutTimeRules.MAX_DURATION]. */
    TOO_LONG,

    /** The end lies before the start (only possible when one of them was kept as recorded in another offset). */
    END_BEFORE_START,

    /** The start or the end lies after now. */
    IN_FUTURE,
}

/** What the times entered by hand resolve to. */
sealed interface WorkoutTimeEntryResult {
    data class Valid(
        val time: WorkoutTime,
    ) : WorkoutTimeEntryResult

    data class Invalid(
        val problem: WorkoutTimeProblem,
    ) : WorkoutTimeEntryResult
}

/**
 * Entering or correcting the times of a day by hand (LOG-10). The user enters times of day to the minute; this turns
 * them into the instants that are stored:
 *
 * - The start is on the record's day ([startDate]; a stored record keeps its start's own day). The end is on the
 *   start's day, or on the next day when it is before the start ("an end before the start is the next day"), which
 *   keeps every entered duration under a day of wall-clock time.
 * - A time is read in the device's current time zone. A wall-clock time that a daylight-saving change skips (spring
 *   forward, 02:30 when the clocks go from 02:00 to 03:00) is moved forward by the length of the gap (03:30); one that
 *   occurs twice (fall back) is the earlier of the two. This is `ZonedDateTime.ofLocal` with no preferred offset.
 *   A time that replaces one recorded in another time zone (the dialog shows that time as it was recorded there) is
 *   read in that time's UTC offset instead.
 * - A time that is left as the dialog showed it keeps its stored instant and offset exactly ([unchanged]), so
 *   correcting only the end of a workout recorded in another time zone does not move its start.
 * - Refused: a duration over [WorkoutTimeRules.MAX_DURATION], an end before the start, a time after now, and an empty
 *   end unless the record being corrected is a running timer (it then keeps running from the corrected start).
 */
object WorkoutTimeEntry {
    /**
     * The record of [date] for a start at [startTime] and an end at [endTime] (null: no end), read in [zone] at [now];
     * [stored] is the record the dialog was opened with, or null.
     */
    fun resolve(
        date: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime?,
        zone: ZoneId,
        now: Instant,
        stored: WorkoutTime?,
    ): WorkoutTimeEntryResult {
        val startDate = startDate(date, stored)
        val start =
            unchanged(stored?.start, startDate, startTime) ?: pointAt(startDate.atTime(startTime), zone, stored?.start)
        val end =
            endTime?.let { time ->
                val endDate = if (time < shown(start)) startDate.plusDays(1) else startDate
                unchanged(stored?.end, endDate, time)
                    ?: pointAt(endDate.atTime(time), zone, stored?.end ?: stored?.start)
            }
        return problem(start, end, now, mayRun = stored?.isRunning == true)?.let(WorkoutTimeEntryResult::Invalid)
            ?: WorkoutTimeEntryResult.Valid(WorkoutTime(date, start, end))
    }

    /** Why [start] and [end] (null: none; allowed only if [mayRun]) cannot be stored at [now], or null if they can. */
    private fun problem(
        start: TimePoint,
        end: TimePoint?,
        now: Instant,
        mayRun: Boolean,
    ): WorkoutTimeProblem? =
        when {
            end == null && !mayRun -> {
                WorkoutTimeProblem.END_MISSING
            }

            start.instant > now || (end != null && end.instant > now) -> {
                WorkoutTimeProblem.IN_FUTURE
            }

            end == null -> {
                null
            }

            end.instant < start.instant -> {
                WorkoutTimeProblem.END_BEFORE_START
            }

            Duration.between(start.instant, end.instant) > WorkoutTimeRules.MAX_DURATION -> {
                WorkoutTimeProblem.TOO_LONG
            }

            else -> {
                null
            }
        }

    /**
     * The day the start is on: the start's own day for a stored record (a record moved with its workout keeps its
     * instants, so its start may lie on another day than the one it belongs to), else the record's day [date].
     */
    fun startDate(
        date: LocalDate,
        stored: WorkoutTime?,
    ): LocalDate = stored?.start?.localDateTime?.toLocalDate() ?: date

    /**
     * The time of day the dialog shows for [point], to the minute; the entry is to the minute, so a stored time
     * with seconds is shown without them and kept as stored while it is left as it is.
     */
    fun shown(point: TimePoint): LocalTime = point.localDateTime.toLocalTime().truncated()

    /** [point] if the user left it as the dialog showed it (the same date and minute), else null. */
    private fun unchanged(
        point: TimePoint?,
        date: LocalDate,
        time: LocalTime,
    ): TimePoint? =
        point?.takeIf {
            it.localDateTime.toLocalDate() == date && shown(it) == time.truncated()
        }

    /**
     * [local] read in [zone]; when it replaces the stored [shownAs] that was recorded in another time zone (its offset
     * did not fit [zone] then), in that time's offset instead, since the dialog showed the time as recorded there.
     */
    private fun pointAt(
        local: LocalDateTime,
        zone: ZoneId,
        shownAs: TimePoint?,
    ): TimePoint {
        val elsewhere = shownAs != null && !zone.rules.isValidOffset(shownAs.localDateTime, shownAs.offset)
        val zoned = ZonedDateTime.ofLocal(local, if (elsewhere) shownAs.offset else zone, null)
        return TimePoint(zoned.toInstant(), zoned.offset)
    }

    private fun LocalTime.truncated(): LocalTime = truncatedTo(ChronoUnit.MINUTES)
}
