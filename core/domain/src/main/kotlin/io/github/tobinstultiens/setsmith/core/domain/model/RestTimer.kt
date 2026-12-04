package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.Duration
import java.time.Instant

/**
 * The stored state of the rest timer (TLS-01). There is one rest timer for the whole app, not one per exercise. What
 * is stored is a moment or an amount, never a count that something has to keep up to date: the remaining time is
 * always derived from it and the clock (`RestTimerRules.view`), so it is right after the app was killed, after the
 * screen was off and after the device slept.
 */
sealed interface RestTimerState {
    /** Not counting; the next start uses the duration the training screen shows. */
    data object Idle : RestTimerState

    /** Counting down until [end] (an instant on the device clock); it was started with [durationSeconds]. */
    data class Running(
        val end: Instant,
        val durationSeconds: Long,
    ) : RestTimerState

    /** Paused with [remainingMillis] still to go of a timer started with [durationSeconds]. */
    data class Paused(
        val remainingMillis: Long,
        val durationSeconds: Long,
    ) : RestTimerState
}

/**
 * What the rest timer is at a given moment, derived from the [RestTimerState] and the clock (`RestTimerRules.view`).
 * A running timer whose end has passed is [Idle]: it has finished.
 */
sealed interface RestTimerView {
    data object Idle : RestTimerView

    /** Counting down to [end]; [remaining] is above zero. */
    data class Running(
        val end: Instant,
        val remaining: Duration,
    ) : RestTimerView

    /** Paused with [remaining] to go. */
    data class Paused(
        val remaining: Duration,
    ) : RestTimerView
}

/** What the user asks the rest timer to do (the training screen's panel, the notification's actions). */
sealed interface RestTimerCommand {
    /** Start counting down [durationSeconds] from now; a running or paused timer starts again from the full time. */
    data class Start(
        val durationSeconds: Long,
    ) : RestTimerCommand

    data object Pause : RestTimerCommand

    data object Resume : RestTimerCommand

    /** Stop and go back to idle. */
    data object Reset : RestTimerCommand
}

/** The action on a set that may start the rest timer automatically (`RestTimerRules.autoStarts`). */
enum class RestTrigger {
    /** A new set was saved. */
    SET_SAVED,

    /** A set was ticked or unticked ("Mark sets complete"). */
    SET_TICKED,
}

/** One change of the stored rest timer: the state [before] and [after] it, read and written as one step. */
data class RestTimerChange(
    val before: RestTimerState,
    val after: RestTimerState,
) {
    val changed: Boolean get() = before != after
}
