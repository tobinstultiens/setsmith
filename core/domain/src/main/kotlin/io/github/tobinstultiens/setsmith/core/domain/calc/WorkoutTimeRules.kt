package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * The rules of the workout timer (LOG-10). See `docs/calculations.md`, "Workout time".
 *
 * - The stored start is the truth: a running timer's elapsed time is always now minus start ([elapsed]), computed
 *   from the injected clock; nothing counts.
 * - A day's duration is end minus start, both absolute instants ([duration]), so a time zone change or a
 *   daylight-saving change during the workout does not change it. A result below zero (the clock was set back
 *   while the timer ran) counts as zero.
 */
object WorkoutTimeRules {
    /** The longest duration a record may get by hand (`WorkoutTimeEntry`). */
    val MAX_DURATION: Duration = Duration.ofHours(24)

    /** End minus start of a finished record, never below zero; null while it runs. */
    fun duration(time: WorkoutTime): Duration? = time.end?.let { between(time.start.instant, it.instant) }

    /** How long the timer has run at [now]: the duration of a finished record, else now minus start, never below zero. */
    fun elapsed(
        time: WorkoutTime,
        now: Instant,
    ): Duration = duration(time) ?: between(time.start.instant, now)

    /** The durations of the finished records among [times], by date; a running timer has none yet. */
    fun durations(times: List<WorkoutTime>): List<WorkoutDuration> =
        times
            .mapNotNull { time -> duration(time)?.let { WorkoutDuration(time.date, it) } }
            .sortedBy { it.date }

    /**
     * Whether saving the set [saved] starts the timer of [today] (auto-start, off by default): only when the option is
     * on, the set was logged by the user ([SetOrigin.LOGGED]), it is a set of today, no other set of today existed
     * before it ([setsOfToday] are today's sets after the save), today has no record yet ([todayRecord], so a stopped
     * or entered time is never replaced) and no other day's timer runs ([running]). Planned sets are not sets here.
     */
    fun autoStarts(
        enabled: Boolean,
        origin: SetOrigin,
        saved: WorkoutSet,
        today: LocalDate,
        setsOfToday: List<WorkoutSet>,
        todayRecord: WorkoutTime?,
        running: List<WorkoutTime>,
    ): Boolean =
        enabled &&
            origin == SetOrigin.LOGGED &&
            saved.date == today &&
            PlannedSets.done(setsOfToday).none { it.id != saved.id } &&
            todayRecord == null &&
            running.isEmpty()

    /**
     * Whether ticking a set of [date] stops the timer of [today] (auto-stop, off by default): only when the option and
     * "Mark sets complete" are on, the change was a tick (not an untick, so unticking never starts it again), the set
     * is a set of today, today's timer runs ([todayRecord]) and every set of today ([setsOfToday], after the tick) is
     * ticked; a set with its drops is one set ([SetCounting.counted]). While today still has a planned set (EFF-06) the
     * workout is not finished and the timer keeps running: a routine day's planned sets are still to do.
     */
    fun autoStops(
        enabled: Boolean,
        markSetsComplete: Boolean,
        isCompleted: Boolean,
        date: LocalDate,
        today: LocalDate,
        setsOfToday: List<WorkoutSet>,
        todayRecord: WorkoutTime?,
    ): Boolean =
        enabled &&
            markSetsComplete &&
            isCompleted &&
            date == today &&
            todayRecord?.isRunning == true &&
            PlannedSets.planned(setsOfToday).isEmpty() &&
            SetCounting.counted(setsOfToday).let { sets -> sets.isNotEmpty() && sets.all { it.isCompleted } }

    /** Today's finished [record] running again from its own start: the time since its end counts too. */
    fun resumed(record: WorkoutTime): WorkoutTime = record.copy(end = null)

    /** A new timer for the day of [record], started at [now]; the recorded times are replaced. */
    fun restarted(
        record: WorkoutTime,
        now: TimePoint,
    ): WorkoutTime = WorkoutTime(record.date, now)

    /**
     * The record of the target day after a workout is moved there (LOG-08): the target's own record if it has one,
     * otherwise the moved day's record, now belonging to [to] with the same instants. A day keeps at most one record,
     * so when both days have one the moved day's record is dropped ([dropsMovedRecord]); the move asks first.
     */
    fun afterMove(
        moved: WorkoutTime?,
        target: WorkoutTime?,
        to: LocalDate,
    ): WorkoutTime? = target ?: moved?.copy(date = to)

    /** Whether a move drops the moved day's record because the target day has one of its own. */
    fun dropsMovedRecord(
        moved: WorkoutTime?,
        target: WorkoutTime?,
    ): Boolean = moved != null && target != null

    private fun between(
        from: Instant,
        to: Instant,
    ): Duration = Duration.between(from, to).takeUnless { it.isNegative } ?: Duration.ZERO
}
