package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/**
 * A moment of a workout timer (LOG-10): the absolute [instant] (stored as UTC epoch milliseconds) and the UTC
 * [offset] the device's clock had then, so the wall-clock time the user saw ([localDateTime]) can be shown again
 * after a time zone change. Durations are always taken between instants, never between wall-clock times.
 */
data class TimePoint(
    val instant: Instant,
    val offset: ZoneOffset,
) {
    /** The date and time of day the user saw at [instant]. */
    val localDateTime: LocalDateTime get() = LocalDateTime.ofInstant(instant, offset)

    companion object {
        /** The current moment of [clock] in its time zone, to the millisecond (what is stored). */
        fun now(clock: Clock): TimePoint = of(clock.instant(), clock)

        /** [instant] to the millisecond, with the offset [clock]'s time zone has at that instant. */
        fun of(
            instant: Instant,
            clock: Clock,
        ): TimePoint {
            val stored = instant.truncatedTo(ChronoUnit.MILLIS)
            return TimePoint(stored, clock.zone.rules.getOffset(stored))
        }
    }
}

/**
 * The time of one day's workout (LOG-10): at most one per [date]. A timer that is running is a record with a
 * [start] and no [end]. [date] is the day the record belongs to: the day it was started for, also when the workout
 * runs past midnight or the record was moved with its workout to another date. The duration is end minus start and
 * nothing else (`WorkoutTimeRules.duration`).
 */
data class WorkoutTime(
    val date: LocalDate,
    val start: TimePoint,
    val end: TimePoint? = null,
) {
    val isRunning: Boolean get() = end == null
}

/** How long the workout of [date] took: a finished record's duration (`WorkoutTimeRules.durations`). */
data class WorkoutDuration(
    val date: LocalDate,
    val duration: Duration,
)

/**
 * Where a logged set comes from, for the auto-start rule (`WorkoutTimeRules.autoStarts`): only a set the user saves
 * ([LOGGED], from the Track tab or a calculator's "Add to workout") may start the timer; a set copied from the
 * history ([COPIED]) never does.
 */
enum class SetOrigin {
    LOGGED,
    COPIED,
}

/** What starting the timer of a day did. */
enum class TimerStart {
    /** The record was created; when asked to, other running timers were stopped in the same write. */
    STARTED,

    /** The day already has a record (running or finished); nothing was written. */
    ALREADY_RECORDED,

    /** Another day's timer is running; nothing was written. */
    OTHER_RUNNING,
}

/** What a compare-and-set write of a day's record ([WorkoutTime]) did. */
enum class WorkoutTimeWrite {
    /** Written. */
    DONE,

    /** The stored record is no longer what the user saw; nothing was written. */
    CHANGED,

    /** The record would run while another day's timer runs; nothing was written. */
    OTHER_RUNNING,
}
