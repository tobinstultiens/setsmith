package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerCommand
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerView
import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** The rest timer's state, arithmetic and auto-start (TLS-01), on a fixed clock. */
class RestTimerRulesTest {
    private val now: Instant = fixedClock("2026-12-03T18:00:00Z").instant()
    private val day = LocalDate.of(2026, 12, 3)

    private fun superset(restAfterFullRound: Boolean) =
        Superset(1, day, "Arms", 0, true, listOf(1L, 2L), restAfterFullRound = restAfterFullRound)

    @Test
    fun `the exercise's default rest time comes before the last used duration, which comes before the default`() {
        assertEquals(150L, RestTimerRules.durationFor(exerciseRestSeconds = 150, lastUsedSeconds = 60))
        assertEquals(60L, RestTimerRules.durationFor(exerciseRestSeconds = null, lastUsedSeconds = 60))
        assertEquals(90L, RestTimerRules.durationFor(exerciseRestSeconds = null, lastUsedSeconds = null))
        assertEquals(90L, RestTimerRules.DEFAULT_SECONDS)
        // A value the timer does not accept counts as not set.
        assertEquals(60L, RestTimerRules.durationFor(exerciseRestSeconds = 0, lastUsedSeconds = 60))
        assertEquals(60L, RestTimerRules.durationFor(exerciseRestSeconds = 1801, lastUsedSeconds = 60))
        assertEquals(90L, RestTimerRules.durationFor(exerciseRestSeconds = -5, lastUsedSeconds = 0))
    }

    @Test
    fun `a duration is one second to thirty minutes`() {
        assertFalse(RestTimerRules.isValidDuration(0))
        assertTrue(RestTimerRules.isValidDuration(1))
        assertTrue(RestTimerRules.isValidDuration(1800))
        assertFalse(RestTimerRules.isValidDuration(1801))
        assertEquals(RestTime.MAX_SECONDS, RestTimerRules.MAX_SECONDS)
        assertEquals(RestDurationError.TOO_SHORT, RestTimerRules.durationError(0))
        assertEquals(null, RestTimerRules.durationError(1))
        assertEquals(null, RestTimerRules.durationError(1800))
        assertEquals(RestDurationError.TOO_LONG, RestTimerRules.durationError(1801))
    }

    @Test
    fun `start runs until now plus the duration, also when it was running or paused`() {
        val start = RestTimerCommand.Start(90)
        val expected = RestTimerState.Running(now.plusSeconds(90), 90)

        assertEquals(expected, RestTimerRules.apply(RestTimerState.Idle, start, now))
        assertEquals(expected, RestTimerRules.apply(RestTimerState.Running(now.plusSeconds(5), 60), start, now))
        assertEquals(expected, RestTimerRules.apply(RestTimerState.Paused(4_000, 60), start, now))
    }

    @Test
    fun `a duration that is not accepted starts nothing`() {
        val running = RestTimerState.Running(now.plusSeconds(5), 60)

        assertEquals(RestTimerState.Idle, RestTimerRules.apply(RestTimerState.Idle, RestTimerCommand.Start(0), now))
        assertEquals(running, RestTimerRules.apply(running, RestTimerCommand.Start(1801), now))
    }

    @Test
    fun `pause keeps the time left to the millisecond and resume runs it from now`() {
        val running = RestTimerState.Running(now.plusMillis(83_250), 90)

        val paused = RestTimerRules.apply(running, RestTimerCommand.Pause, now)
        assertEquals(RestTimerState.Paused(83_250, 90), paused)

        // Ten minutes later the paused timer still has the same time left.
        val later = now.plus(Duration.ofMinutes(10))
        assertEquals(RestTimerView.Paused(Duration.ofMillis(83_250)), RestTimerRules.view(paused, later))
        val resumed = RestTimerRules.apply(paused, RestTimerCommand.Resume, later)
        assertEquals(RestTimerState.Running(later.plusMillis(83_250), 90), resumed)
    }

    @Test
    fun `pause and resume change nothing where they do not apply`() {
        val finished = RestTimerState.Running(now.minusSeconds(1), 90)

        assertEquals(RestTimerState.Idle, RestTimerRules.apply(RestTimerState.Idle, RestTimerCommand.Pause, now))
        assertEquals(RestTimerState.Idle, RestTimerRules.apply(RestTimerState.Idle, RestTimerCommand.Resume, now))
        // A timer whose end has passed is not turned into a paused one: it has finished.
        assertEquals(finished, RestTimerRules.apply(finished, RestTimerCommand.Pause, now))
        assertEquals(finished, RestTimerRules.apply(finished, RestTimerCommand.Resume, now))
        val paused = RestTimerState.Paused(1_000, 90)
        assertEquals(paused, RestTimerRules.apply(paused, RestTimerCommand.Pause, now))
    }

    @Test
    fun `reset makes any timer idle`() {
        for (state in listOf(RestTimerState.Idle, RestTimerState.Running(now, 1), RestTimerState.Paused(5, 1))) {
            assertEquals(RestTimerState.Idle, RestTimerRules.apply(state, RestTimerCommand.Reset, now))
        }
    }

    @Test
    fun `the remaining time is always derived from the stored end`() {
        val running = RestTimerState.Running(now.plusSeconds(90), 90)

        assertEquals(RestTimerView.Running(running.end, Duration.ofSeconds(90)), RestTimerRules.view(running, now))
        assertEquals(
            RestTimerView.Running(running.end, Duration.ofMillis(29_500)),
            RestTimerRules.view(running, now.plusMillis(60_500)),
        )
        // At the end and after it the timer has finished, whatever happened in between (the app was killed).
        assertEquals(RestTimerView.Idle, RestTimerRules.view(running, running.end))
        assertEquals(RestTimerView.Idle, RestTimerRules.view(running, running.end.plus(Duration.ofHours(3))))
        assertEquals(RestTimerView.Idle, RestTimerRules.view(RestTimerState.Idle, now))
        assertEquals(RestTimerView.Idle, RestTimerRules.view(RestTimerState.Paused(0, 90), now))
    }

    @Test
    fun `the end finishes exactly the timer that was running until it, once`() {
        val running = RestTimerState.Running(now, 90)

        assertEquals(RestTimerState.Idle, RestTimerRules.finish(running, now, now))
        assertEquals(RestTimerState.Idle, RestTimerRules.finish(running, now, now.plusSeconds(4)))
        // Not before its end, not another timer, not a paused or reset one.
        assertEquals(running, RestTimerRules.finish(running, now, now.minusMillis(1)))
        assertEquals(running, RestTimerRules.finish(running, now.minusSeconds(30), now))
        val paused = RestTimerState.Paused(10_000, 90)
        assertEquals(paused, RestTimerRules.finish(paused, now, now))
        assertEquals(RestTimerState.Idle, RestTimerRules.finish(RestTimerState.Idle, now, now))
    }

    @Test
    fun `the shown seconds are rounded up, so the last second shows 0_01 and the end 0_00`() {
        assertEquals(90L, RestTimerRules.displaySeconds(Duration.ofSeconds(90)))
        assertEquals(90L, RestTimerRules.displaySeconds(Duration.ofMillis(89_001)))
        assertEquals(89L, RestTimerRules.displaySeconds(Duration.ofMillis(89_000)))
        assertEquals(1L, RestTimerRules.displaySeconds(Duration.ofMillis(1)))
        assertEquals(0L, RestTimerRules.displaySeconds(Duration.ZERO))
        assertEquals(0L, RestTimerRules.displaySeconds(Duration.ofSeconds(-3)))
    }

    @Test
    fun `the end alerts from the moment it is reached until a minute later, not before and not after`() {
        assertFalse(RestTimerRules.alertsAt(now, now.minusMillis(1)))
        assertTrue(RestTimerRules.alertsAt(now, now))
        assertTrue(RestTimerRules.alertsAt(now, now.plusSeconds(60)))
        assertFalse(RestTimerRules.alertsAt(now, now.plusSeconds(60).plusMillis(1)))
        assertFalse(RestTimerRules.alertsAt(now, now.plus(Duration.ofHours(2))))
    }

    @Test
    fun `the device is kept awake ten seconds longer than the time left`() {
        assertEquals(Duration.ofSeconds(100), RestTimerRules.keepAwakeFor(Duration.ofSeconds(90)))
        assertEquals(Duration.ofSeconds(10), RestTimerRules.keepAwakeFor(Duration.ofSeconds(-4)))
    }

    private fun autoStarts(
        enabled: Boolean = true,
        origin: SetOrigin = SetOrigin.LOGGED,
        trigger: RestTrigger = RestTrigger.SET_SAVED,
        markSetsComplete: Boolean = false,
        isCompleted: Boolean = false,
        superset: Superset? = null,
        roundComplete: Boolean = false,
    ) = RestTimerRules.autoStarts(enabled, origin, trigger, markSetsComplete, isCompleted, superset, roundComplete)

    @Test
    fun `without Mark sets complete auto-start fires when a new set is saved, and only then`() {
        assertTrue(autoStarts())
        assertFalse("option off", autoStarts(enabled = false))
        assertFalse("copied sets never", autoStarts(origin = SetOrigin.COPIED))
        assertFalse("ticks do not", autoStarts(trigger = RestTrigger.SET_TICKED, isCompleted = true))
    }

    @Test
    fun `with Mark sets complete auto-start fires when a set is ticked instead, never when unticked`() {
        assertTrue(autoStarts(markSetsComplete = true, trigger = RestTrigger.SET_TICKED, isCompleted = true))
        assertFalse(autoStarts(markSetsComplete = true, trigger = RestTrigger.SET_TICKED, isCompleted = false))
        assertFalse("saving does not", autoStarts(markSetsComplete = true, trigger = RestTrigger.SET_SAVED))
        assertFalse(
            autoStarts(enabled = false, markSetsComplete = true, trigger = RestTrigger.SET_TICKED, isCompleted = true),
        )
    }

    @Test
    fun `in a superset that rests after a full round, only a completed round starts it`() {
        assertFalse(autoStarts(superset = superset(restAfterFullRound = true), roundComplete = false))
        assertTrue(autoStarts(superset = superset(restAfterFullRound = true), roundComplete = true))
        // Without the option every set starts it, round or not.
        assertTrue(autoStarts(superset = superset(restAfterFullRound = false), roundComplete = false))
        assertTrue(
            autoStarts(
                markSetsComplete = true,
                trigger = RestTrigger.SET_TICKED,
                isCompleted = true,
                superset = superset(restAfterFullRound = true),
                roundComplete = true,
            ),
        )
    }

    @Test
    fun `the beep volume is a step of ten from 10 to 100 percent`() {
        assertEquals(RestTimerOptions.DEFAULT_BEEP_VOLUME, RestTimerOptions.beepVolume(null))
        assertEquals(80, RestTimerOptions.DEFAULT_BEEP_VOLUME)
        assertEquals(10, RestTimerOptions.beepVolume(0))
        assertEquals(10, RestTimerOptions.beepVolume(-20))
        assertEquals(50, RestTimerOptions.beepVolume(46))
        assertEquals(40, RestTimerOptions.beepVolume(44))
        assertEquals(100, RestTimerOptions.beepVolume(100))
        assertEquals(100, RestTimerOptions.beepVolume(250))
    }
}
