package io.github.tobinstultiens.setsmith.shared

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeRules
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The clock the screens read the time from, for what only the display needs: a running workout timer's elapsed time
 * ticks from its stored start (LOG-10), never by writing anything. `MainActivity` provides the injected clock; tests
 * provide their own.
 */
val LocalClock = staticCompositionLocalOf<Clock> { error("No clock: MainActivity provides LocalClock") }

/**
 * How long the workout [time] has run, read again every second from [LocalClock] while it runs. Derived from the
 * stored start each time ([WorkoutTimeRules.elapsed]), so it is right after the app was killed or the screen was away.
 */
@Composable
fun rememberElapsed(time: WorkoutTime): Duration {
    val clock = LocalClock.current
    val elapsed by produceState(WorkoutTimeRules.elapsed(time, clock.instant()), time, clock) {
        while (time.isRunning) {
            value = WorkoutTimeRules.elapsed(time, clock.instant())
            delay(untilNextSecond(time.start.instant, clock.instant()))
        }
        value = WorkoutTimeRules.elapsed(time, clock.instant())
    }
    return elapsed
}

/** Milliseconds until the elapsed time since [start] reaches its next whole second at [now]. */
private fun untilNextSecond(
    start: Instant,
    now: Instant,
): Long {
    val millis = Duration.between(start, now).toMillis()
    return if (millis < 0) MILLIS_PER_SECOND else MILLIS_PER_SECOND - millis % MILLIS_PER_SECOND
}

private const val MILLIS_PER_SECOND = 1000L

/** A workout duration as the timer shows it: `0:42:07`, hours not limited to a day's worth. */
fun formatTimerDuration(
    duration: Duration,
    locale: Locale,
): String {
    val (hours, minutes, seconds) = Durations.split(duration.seconds)
    return "%d:%02d:%02d".format(locale, hours, minutes, seconds)
}

/**
 * A finished or stopped workout's length in words, hours and minutes: `52 min`, `1 h 05 min` (a running timer keeps
 * the ticking [formatTimerDuration]). Seconds are dropped, not rounded up, so a workout of 52 minutes and 59 seconds
 * is `52 min` and one under a minute is `0 min`.
 */
fun formatDurationInWords(
    duration: Duration,
    resources: Resources,
): String {
    val (hours, minutes) = Durations.split(duration.seconds)
    return if (hours == 0L) {
        resources.getString(R.string.duration_minutes, minutes)
    } else {
        resources.getString(R.string.duration_hours_minutes, hours, minutes)
    }
}

/** A time of day in the device's 12 or 24 hour format and the screen's language: `18:05` or `6:05 PM`. */
@Composable
fun formatTimeOfDay(time: LocalTime): String {
    val locale = LocalConfiguration.current.locales[0]
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return time.format(timeOfDayFormatter(locale, is24Hour))
}

/** The formatter behind [formatTimeOfDay]. */
fun timeOfDayFormatter(
    locale: Locale,
    is24Hour: Boolean,
): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm"), locale)
