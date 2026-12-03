package io.github.tobinstultiens.setsmith.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimerRules
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerView
import kotlinx.coroutines.delay
import java.time.Duration
import java.util.Locale

/** A rest time in whole seconds as the rest timer shows it (TLS-01): `1:30`, `0:05`, `30:00`. */
fun formatRestTime(
    seconds: Long,
    locale: Locale,
): String {
    val shown = seconds.coerceAtLeast(0)
    return "%d:%02d".format(locale, shown / Durations.SECONDS_PER_MINUTE, shown % Durations.SECONDS_PER_MINUTE)
}

/** The time a running or paused rest timer shows for [remaining], rounded up ([RestTimerRules.displaySeconds]). */
fun formatRestRemaining(
    remaining: Duration,
    locale: Locale,
): String = formatRestTime(RestTimerRules.displaySeconds(remaining), locale)

/**
 * What the rest timer [state] is now, read again from [LocalClock] each time the shown second changes while it runs
 * (TLS-01). Derived from the stored end each time ([RestTimerRules.view]), so it is right after the app was killed or
 * the screen was away, and it turns idle by itself at the end. An idle timer needs no clock and does not tick.
 */
@Composable
fun rememberRestTimerView(state: RestTimerState): RestTimerView {
    if (state == RestTimerState.Idle) return RestTimerView.Idle
    val clock = LocalClock.current
    val view by produceState(RestTimerRules.view(state, clock.instant()), state, clock) {
        while (true) {
            val now = RestTimerRules.view(state, clock.instant())
            value = now
            if (now !is RestTimerView.Running) break
            // Until the shown (rounded up) second changes: the remaining time drops to a whole second.
            val millis = now.remaining.toMillis()
            delay((millis % MILLIS_PER_SECOND).takeIf { it > 0 } ?: MILLIS_PER_SECOND)
        }
    }
    return view
}

private const val MILLIS_PER_SECOND = 1000L
