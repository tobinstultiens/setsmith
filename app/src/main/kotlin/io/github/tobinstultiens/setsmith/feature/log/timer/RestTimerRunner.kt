package io.github.tobinstultiens.setsmith.feature.log.timer

import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimerRules
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerView
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** What [RestTimerRunner] does on the device: the service's notification, wake lock and alert. */
internal interface RestTimerHost {
    /** Shows the countdown to [end] of a timer started with [durationSeconds]. */
    fun showRunning(
        end: Instant,
        durationSeconds: Long,
    )

    /** Shows a paused timer with [remaining] to go. */
    fun showPaused(remaining: Duration)

    /** Keeps the CPU awake for [duration] (a partial wake lock with that timeout), replacing an earlier one. */
    fun keepAwake(duration: Duration)

    /** Lets the CPU sleep again. */
    fun releaseAwake()

    /** Vibrates and beeps as [options] say. Starts the alert and returns; it plays on even if the service stops. */
    fun alert(options: RestTimerOptions)

    /** Shows "Rest over". */
    fun showFinished()

    /** Takes the ongoing notification down and stops the service. */
    fun stop()
}

/**
 * What the rest timer's foreground service does (TLS-01), apart from Android: it follows the stored timer and acts on
 * every change, and on each start of the service ([onStart]), as the stored state and the clock say
 * ([RestTimerRules.view]):
 *
 * - Running: shows the countdown, keeps the CPU awake a little longer than the time left, waits until the end and
 *   finishes the timer ([finish], one read-and-write). Only the call that finished it alerts, and only within
 *   [RestTimerRules.LATE_ALERT_LIMIT] of the end: once, and never for a timer that was paused, reset or started again
 *   meanwhile.
 * - Paused: shows the time left, lets the CPU sleep.
 * - Idle: lets the CPU sleep and stops the service. A running timer whose end passed while nothing waited for it (the
 *   app was killed) is finished silently: no late alert.
 *
 * The end is handled without being cancelled by the change it writes itself, so the alert is never cut off.
 */
internal class RestTimerRunner(
    private val states: Flow<RestTimerState>,
    private val finish: suspend (Instant) -> Boolean,
    private val options: suspend () -> RestTimerOptions,
    private val clock: Clock,
    private val host: RestTimerHost,
) {
    private val starts = MutableStateFlow(0)

    // The end this runner showed a countdown to and waited for; only that end may alert.
    private var watchedEnd: Instant? = null

    /** The service was started again (an action, or the app opened): looks at the stored state again. */
    fun onStart() {
        starts.value += 1
    }

    /** Follows the stored timer until the coroutine is cancelled (the service is destroyed). */
    suspend fun run() {
        combine(states, starts) { state, _ -> state }.collectLatest(::follow)
    }

    private suspend fun follow(state: RestTimerState) {
        when (val view = RestTimerRules.view(state, clock.instant())) {
            is RestTimerView.Running -> {
                watchedEnd = view.end
                host.showRunning(view.end, (state as RestTimerState.Running).durationSeconds)
                host.keepAwake(RestTimerRules.keepAwakeFor(view.remaining))
                waitUntil(view.end)
                end(state)
            }

            is RestTimerView.Paused -> {
                watchedEnd = null
                host.releaseAwake()
                host.showPaused(view.remaining)
            }

            RestTimerView.Idle -> {
                if (state is RestTimerState.Running) {
                    // Its end has passed: finish it, which brings the idle state that stops the service.
                    end(state)
                } else {
                    watchedEnd = null
                    host.releaseAwake()
                    host.stop()
                }
            }
        }
    }

    /** Waits until the clock reaches [end], checking the clock again at least once a minute. */
    private suspend fun waitUntil(end: Instant) {
        while (true) {
            val left = Duration.between(clock.instant(), end)
            if (left.isNegative || left.isZero) return
            delay(left.coerceAtMost(MAX_WAIT).toMillis().coerceAtLeast(1))
        }
    }

    private suspend fun end(state: RestTimerState.Running) =
        withContext(NonCancellable) {
            val alerts = watchedEnd == state.end && RestTimerRules.alertsAt(state.end, clock.instant())
            val chosen = if (alerts) options() else null
            if (finish(state.end) && chosen != null) {
                host.alert(chosen)
                host.showFinished()
            }
        }

    private companion object {
        val MAX_WAIT: Duration = Duration.ofMinutes(1)
    }
}
