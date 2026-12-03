package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeEntry
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeEntryResult
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeProblem
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeRules
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/**
 * Starts today's workout timer (LOG-10) now, by the injected clock. The day is today's date in the clock's time
 * zone; the record keeps belonging to it when the workout runs past midnight. With [stopRunning][invoke] another
 * day's running timer is stopped now in the same write (the user confirmed that); without it, it refuses the start.
 */
class StartWorkoutTimerUseCase
    @Inject
    constructor(
        private val times: WorkoutTimeRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(stopRunning: Boolean = false): TimerStart =
            times.startWorkoutTime(LocalDate.now(clock), TimePoint.now(clock), stopRunning)
    }

/**
 * Stops the running timer of a day now. The one way a timer is stopped: the home screen's "Stop", the
 * notification's "Stop" (also in a process just started for it) and auto-stop all come here.
 */
class StopWorkoutTimerUseCase
    @Inject
    constructor(
        private val times: WorkoutTimeRepository,
        private val clock: Clock,
    ) {
        /** False when the timer of [date] was not running (already stopped elsewhere). */
        suspend operator fun invoke(date: LocalDate): Boolean = times.stopWorkoutTime(date, TimePoint.now(clock))
    }

/** What happened to times entered by hand. */
sealed interface WorkoutTimeEntryOutcome {
    data object Saved : WorkoutTimeEntryOutcome

    /** The times are refused ([WorkoutTimeEntry]); nothing was written. */
    data class Invalid(
        val problem: WorkoutTimeProblem,
    ) : WorkoutTimeEntryOutcome

    /** The day's record changed since the dialog opened (the timer was stopped meanwhile); nothing was written. */
    data object Changed : WorkoutTimeEntryOutcome

    /** The record would keep running while another day's timer runs; nothing was written. */
    data object OtherRunning : WorkoutTimeEntryOutcome
}

/** Stores the start and end of a day entered or corrected by hand ([WorkoutTimeEntry]). */
class SaveWorkoutTimeUseCase
    @Inject
    constructor(
        private val times: WorkoutTimeRepository,
        private val clock: Clock,
    ) {
        /** [seen] is the record the dialog was opened with, or null; [end] null keeps a running timer running. */
        suspend operator fun invoke(
            date: LocalDate,
            start: LocalTime,
            end: LocalTime?,
            seen: WorkoutTime?,
        ): WorkoutTimeEntryOutcome =
            when (val entry = WorkoutTimeEntry.resolve(date, start, end, clock.zone, clock.instant(), seen)) {
                is WorkoutTimeEntryResult.Invalid -> WorkoutTimeEntryOutcome.Invalid(entry.problem)
                is WorkoutTimeEntryResult.Valid -> outcome(times.saveWorkoutTime(entry.time, seen))
            }

        private fun outcome(write: WorkoutTimeWrite): WorkoutTimeEntryOutcome =
            when (write) {
                WorkoutTimeWrite.DONE -> WorkoutTimeEntryOutcome.Saved
                WorkoutTimeWrite.CHANGED -> WorkoutTimeEntryOutcome.Changed
                WorkoutTimeWrite.OTHER_RUNNING -> WorkoutTimeEntryOutcome.OtherRunning
            }
    }

/** How a finished timer of today is taken up again. */
enum class TimerRestart {
    /** Runs again from its recorded start ([WorkoutTimeRules.resumed]): the end is dropped. */
    RESUME,

    /** Starts again now ([WorkoutTimeRules.restarted]): the recorded start and end are replaced. */
    RESTART,
}

/**
 * Resumes or restarts today's finished timer, after the user confirmed it. Only a finished record of today qualifies;
 * the write is refused when the record changed since it was shown or another day's timer runs.
 */
class RestartWorkoutTimerUseCase
    @Inject
    constructor(
        private val times: WorkoutTimeRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(
            seen: WorkoutTime,
            mode: TimerRestart,
        ): WorkoutTimeWrite {
            if (seen.isRunning || seen.date != LocalDate.now(clock)) return WorkoutTimeWrite.CHANGED
            val next =
                when (mode) {
                    TimerRestart.RESUME -> WorkoutTimeRules.resumed(seen)
                    TimerRestart.RESTART -> WorkoutTimeRules.restarted(seen, TimePoint.now(clock))
                }
            return times.saveWorkoutTime(next, seen)
        }
    }

/**
 * The workout durations per day from [from][invoke] to [to][invoke] (both included) that the analysis screen (PRG-06)
 * plots: one per day with a finished record, end minus start and never below zero ([WorkoutTimeRules.durations]); a
 * running timer has no duration yet.
 */
class GetWorkoutDurationsUseCase
    @Inject
    constructor(
        private val times: WorkoutTimeRepository,
    ) {
        suspend operator fun invoke(
            from: LocalDate,
            to: LocalDate,
        ): List<WorkoutDuration> = WorkoutTimeRules.durations(times.getWorkoutTimesBetween(from, to))
    }
