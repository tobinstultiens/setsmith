package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerCommand
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerView
import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import java.time.Duration
import java.time.Instant

/** Why a duration typed for the rest timer cannot be started ([RestTimerRules.durationError]). */
enum class RestDurationError {
    /** Zero: nothing to count down. */
    TOO_SHORT,

    /** Longer than [RestTimerRules.MAX_SECONDS]. */
    TOO_LONG,
}

/**
 * The rules of the rest timer (TLS-01). See `docs/calculations.md`, "Rest timer".
 *
 * - The stored state is an end moment while the timer runs and the time left while it is paused ([RestTimerState]).
 *   What the timer shows is always derived from it and the clock ([view]); nothing counts down in memory, so the
 *   time is right after the app was killed, the screen was off or the device slept.
 * - A running timer whose end has passed has finished: it shows as idle, whether or not anything was there to alert
 *   at the end.
 */
object RestTimerRules {
    /** The duration used when the exercise has no default rest time and none was set by hand yet: 1:30. */
    const val DEFAULT_SECONDS = 90L

    /** The longest rest the timer accepts, the same as an exercise's default rest time (`RestTime`): 30:00. */
    const val MAX_SECONDS = RestTime.MAX_SECONDS

    /** How much longer than the remaining time the device is kept awake for the alert ([keepAwakeFor]). */
    val KEEP_AWAKE_MARGIN: Duration = Duration.ofSeconds(10)

    /** How late after the end the alert may still sound ([alertsAt]); later than that it stays silent. */
    val LATE_ALERT_LIMIT: Duration = Duration.ofMinutes(1)

    private const val MILLIS_PER_SECOND = 1000L

    /** Whether the timer may count down [seconds]: at least one second and at most [MAX_SECONDS]. */
    fun isValidDuration(seconds: Long): Boolean = seconds in 1..MAX_SECONDS

    /** Why the timer cannot count down [seconds], or null when [isValidDuration]. */
    fun durationError(seconds: Long): RestDurationError? =
        when {
            seconds < 1 -> RestDurationError.TOO_SHORT
            seconds > MAX_SECONDS -> RestDurationError.TOO_LONG
            else -> null
        }

    /**
     * The duration the timer starts with for an exercise: its default rest time ([exerciseRestSeconds], EXR-03) when
     * it has one, otherwise the duration last set by hand ([lastUsedSeconds]), otherwise [DEFAULT_SECONDS]. A value
     * that [isValidDuration] refuses counts as not set.
     */
    fun durationFor(
        exerciseRestSeconds: Long?,
        lastUsedSeconds: Long?,
    ): Long =
        exerciseRestSeconds?.takeIf(::isValidDuration)
            ?: lastUsedSeconds?.takeIf(::isValidDuration)
            ?: DEFAULT_SECONDS

    /**
     * The state after [command] at [now]:
     * - Start: running until now plus the duration, also when it was running or paused (it starts again from the
     *   full time); a duration [isValidDuration] refuses changes nothing.
     * - Pause: a running timer keeps the time it has left (to the millisecond); anything else stays as it is, so a
     *   timer that has just finished is not turned into a paused one.
     * - Resume: a paused timer runs until now plus the time it had left; anything else stays as it is.
     * - Reset: idle.
     */
    fun apply(
        state: RestTimerState,
        command: RestTimerCommand,
        now: Instant,
    ): RestTimerState =
        when (command) {
            is RestTimerCommand.Start -> {
                if (isValidDuration(command.durationSeconds)) {
                    RestTimerState.Running(now.plusSeconds(command.durationSeconds), command.durationSeconds)
                } else {
                    state
                }
            }

            RestTimerCommand.Pause -> {
                val shown = view(state, now)
                if (state is RestTimerState.Running && shown is RestTimerView.Running) {
                    RestTimerState.Paused(shown.remaining.toMillis(), state.durationSeconds)
                } else {
                    state
                }
            }

            RestTimerCommand.Resume -> {
                if (state is RestTimerState.Paused) {
                    RestTimerState.Running(now.plusMillis(state.remainingMillis), state.durationSeconds)
                } else {
                    state
                }
            }

            RestTimerCommand.Reset -> {
                RestTimerState.Idle
            }
        }

    /** What [state] is at [now]: a running timer whose end is not after [now] has finished and is idle. */
    fun view(
        state: RestTimerState,
        now: Instant,
    ): RestTimerView =
        when (state) {
            RestTimerState.Idle -> {
                RestTimerView.Idle
            }

            is RestTimerState.Running -> {
                val remaining = Duration.between(now, state.end)
                if (remaining.isNegative || remaining.isZero) {
                    RestTimerView.Idle
                } else {
                    RestTimerView.Running(state.end, remaining)
                }
            }

            is RestTimerState.Paused -> {
                if (state.remainingMillis > 0) {
                    RestTimerView.Paused(Duration.ofMillis(state.remainingMillis))
                } else {
                    RestTimerView.Idle
                }
            }
        }

    /**
     * The state once the timer that was running until [end] has reached it at [now]: idle, but only if [state] is
     * still exactly that timer and [now] is not before [end]. Anything else (paused, reset, started again meanwhile)
     * stays as it is, so the end of a timer is acted on once and never for a timer that replaced it.
     */
    fun finish(
        state: RestTimerState,
        end: Instant,
        now: Instant,
    ): RestTimerState =
        if (state is RestTimerState.Running && state.end == end && !now.isBefore(end)) RestTimerState.Idle else state

    /**
     * The whole seconds the timer shows for [remaining]: rounded up, so a fresh 1:30 shows 1:30, the last second
     * shows 0:01 and 0:00 only at the end. Never below zero.
     */
    fun displaySeconds(remaining: Duration): Long {
        val millis = remaining.toMillis().coerceAtLeast(0)
        return (millis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
    }

    /**
     * Whether the end of a timer, reached at [end] and acted on at [now], still alerts: only within [LATE_ALERT_LIMIT]
     * of it. An end that passed while nothing was there to act on it (the app was killed, the device was off) is
     * finished silently: an alert minutes later would only startle.
     */
    fun alertsAt(
        end: Instant,
        now: Instant,
    ): Boolean = !now.isBefore(end) && Duration.between(end, now) <= LATE_ALERT_LIMIT

    /** How long the device is kept awake for a timer with [remaining] to go: a little longer, for the alert. */
    fun keepAwakeFor(remaining: Duration): Duration = remaining.coerceAtLeast(Duration.ZERO).plus(KEEP_AWAKE_MARGIN)

    /**
     * Whether an action on a set starts the rest timer automatically. Only when the option is on ([enabled]), only
     * for a set the user logs ([SetOrigin.LOGGED]: copies never start it), and:
     * - with "Mark sets complete" off ([markSetsComplete]): when a new set is saved ([RestTrigger.SET_SAVED]);
     * - with it on: when a set is ticked ([RestTrigger.SET_TICKED] with [isCompleted]); saving does not start it then,
     *   and unticking never does.
     *
     * When the set's exercise is in a superset ([superset]) with "Rest after a full round" on, only when the action
     * completed a round of the superset ([roundComplete], `SupersetRounds.isRoundComplete`). Updating an existing set
     * is not an action here at all.
     */
    fun autoStarts(
        enabled: Boolean,
        origin: SetOrigin,
        trigger: RestTrigger,
        markSetsComplete: Boolean,
        isCompleted: Boolean,
        superset: Superset?,
        roundComplete: Boolean,
    ): Boolean {
        val triggered =
            if (markSetsComplete) {
                trigger == RestTrigger.SET_TICKED && isCompleted
            } else {
                trigger == RestTrigger.SET_SAVED
            }
        val roundRuleHolds = superset == null || !superset.restAfterFullRound || roundComplete
        return enabled && origin == SetOrigin.LOGGED && triggered && roundRuleHolds
    }

    /**
     * A stored beep volume as the timer uses it: rounded to the nearest step of [RestTimerOptions.BEEP_VOLUME_STEP]
     * and kept between [RestTimerOptions.MIN_BEEP_VOLUME] and [RestTimerOptions.MAX_BEEP_VOLUME]; none stored is
     * [RestTimerOptions.DEFAULT_BEEP_VOLUME].
     */
    fun beepVolume(stored: Int?): Int {
        val step = RestTimerOptions.BEEP_VOLUME_STEP
        val percent = stored ?: return RestTimerOptions.DEFAULT_BEEP_VOLUME
        val rounded = (percent.coerceAtLeast(0) + step / 2) / step * step
        return rounded.coerceIn(RestTimerOptions.MIN_BEEP_VOLUME, RestTimerOptions.MAX_BEEP_VOLUME)
    }
}
