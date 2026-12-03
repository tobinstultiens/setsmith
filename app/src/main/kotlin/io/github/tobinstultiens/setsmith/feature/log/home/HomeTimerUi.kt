package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeProblem
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeRules
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/**
 * The workout timer of the selected day (LOG-10) as the home screen shows it.
 *
 * [time] is the selected day's record: none, running or finished. [otherRunning] is a running timer of another day
 * (left over from an earlier day): only one timer runs at a time, so starting today's first asks what to do with it.
 * The elapsed time is not part of the state: the screen derives it from [WorkoutTime.start] with its own clock tick.
 * [options] are the two automatic options; [markSetsComplete] tells whether auto-stop can work at all.
 * [todayIsNow] is the new date when the date changed while the selected day was shown as today. The rest is what the
 * user has open: the hand-entry [entry], a [question] to confirm, the notification permission step [permission], and
 * a [message] about a write that did not happen.
 */
data class HomeTimerUi(
    val date: LocalDate,
    val today: LocalDate,
    val time: WorkoutTime? = null,
    val otherRunning: WorkoutTime? = null,
    val options: WorkoutTimerOptions = WorkoutTimerOptions.Default,
    val markSetsComplete: Boolean = false,
    val todayIsNow: LocalDate? = null,
    val entry: WorkoutTimeEntryUi? = null,
    val question: TimerQuestion? = null,
    val permission: TimerPermissionStep? = null,
    val message: TimerMessage? = null,
) {
    val isToday: Boolean get() = date == today

    /** A timer can be started only for today, and only once per day. */
    val canStart: Boolean get() = isToday && time == null

    /** Resume and restart take up today's finished timer again. */
    val canRestart: Boolean get() = isToday && time != null && !time.isRunning

    /** The timer row is shown for today and for every day that has a record. */
    val showsRow: Boolean get() = isToday || time != null

    /** The finished record's duration, end minus start and never below zero; null while running or without one. */
    val duration: Duration? get() = time?.let(WorkoutTimeRules::duration)
}

/** A question about the timer that the user has to confirm; nothing is written before. */
sealed interface TimerQuestion {
    /** Delete the start and end of [time]'s day. */
    data class Clear(
        val time: WorkoutTime,
    ) : TimerQuestion

    /** Let today's finished [time] run on from its recorded start; the end is dropped. */
    data class Resume(
        val time: WorkoutTime,
    ) : TimerQuestion

    /** Start today's timer again from now; the recorded start and end of [time] are replaced. */
    data class Restart(
        val time: WorkoutTime,
    ) : TimerQuestion

    /** Start today's timer while [other] (another day's) runs: stop it now, or enter its end by hand. */
    data class OtherRunning(
        val other: WorkoutTime,
    ) : TimerQuestion
}

/**
 * The notification permission (Android 13+, asked once, LOG-10): [REASON] shows why it is wanted; [REQUEST] asks the
 * screen to show the system's question, after which the screen reports back.
 */
enum class TimerPermissionStep {
    REASON,
    REQUEST,
}

/** Why a timer write did not happen. */
enum class TimerMessage {
    /** The record changed since it was shown (stopped from the notification, another screen); nothing was written. */
    CHANGED,

    /** Another day's timer runs; nothing was written. */
    OTHER_RUNNING,
}

/**
 * The dialog to enter or correct the start and end of [date] by hand. [start] and [end] are the times of day typed
 * (null: not entered yet; an empty end keeps a running timer running). [startDate] is the day the start is on, and
 * [endsNextDay] says the end is on the day after it ("an end before the start is the next day"). [stored] is the
 * record the dialog was opened with (null: none), which the save is checked against. [result] is what the times
 * resolve to now ([duration] or [problem]); [failure] is a save that did not happen.
 */
data class WorkoutTimeEntryUi(
    val date: LocalDate,
    val startDate: LocalDate,
    val start: LocalTime?,
    val end: LocalTime?,
    val stored: WorkoutTime?,
    val endsNextDay: Boolean = false,
    val duration: Duration? = null,
    val problem: WorkoutTimeProblem? = null,
    val failure: TimerMessage? = null,
) {
    /** A running timer may be saved without an end (it keeps running from the corrected start). */
    val keepsRunning: Boolean get() = stored?.isRunning == true && end == null

    val canSave: Boolean get() = start != null && problem == null

    val canClear: Boolean get() = stored != null
}
