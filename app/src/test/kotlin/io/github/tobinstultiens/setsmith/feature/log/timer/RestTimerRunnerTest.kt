package io.github.tobinstultiens.setsmith.feature.log.timer

import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerCommand
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.usecase.ControlRestTimerUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FinishRestTimerUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * What the rest timer's service does (TLS-01), apart from Android: it follows the stored timer, keeps the CPU awake
 * while it runs, alerts once at the end and only for the timer it waited for, finishes silently a timer whose end
 * passed while the app was not running, and stops when the timer is idle. On virtual time: the clock is the test
 * scheduler's.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RestTimerRunnerTest {
    private val start: Instant = Instant.parse("2026-12-03T18:00:00Z")

    /** The test scheduler's virtual time as a clock, so waiting and reading the time agree. */
    private class SchedulerClock(
        private val scheduler: TestCoroutineScheduler,
        private val start: Instant,
    ) : Clock() {
        override fun instant(): Instant = start.plusMillis(scheduler.currentTime)

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId?): Clock = this
    }

    private class FakeHost : RestTimerHost {
        val events = mutableListOf<String>()
        val alerts = mutableListOf<RestTimerOptions>()

        override fun showRunning(
            end: Instant,
            durationSeconds: Long,
        ) {
            events += "running $end $durationSeconds"
        }

        override fun showPaused(remaining: Duration) {
            events += "paused ${remaining.toMillis()}"
        }

        override fun keepAwake(duration: Duration) {
            events += "awake ${duration.seconds}"
        }

        override fun releaseAwake() {
            events += "release"
        }

        override fun alert(options: RestTimerOptions) {
            alerts += options
            events += "alert"
        }

        override fun showFinished() {
            events += "finished"
        }

        override fun stop() {
            events += "stop"
        }
    }

    private class Setup(
        scope: TestScope,
        initial: RestTimerState,
        val options: RestTimerOptions = RestTimerOptions(vibrate = true, beep = false),
    ) {
        val clock = SchedulerClock(scope.testScheduler, Instant.parse("2026-12-03T18:00:00Z"))
        val timer = FakeRestTimerStateRepository(initial)
        val control = ControlRestTimerUseCase(timer, clock)
        val host = FakeHost()
        val runner =
            RestTimerRunner(
                states = timer.state,
                finish = { FinishRestTimerUseCase(timer, clock)(it) },
                options = { options },
                clock = clock,
                host = host,
            )

        init {
            scope.backgroundScope.launch { runner.run() }
            scope.runCurrent()
        }
    }

    @Test
    fun `a running timer is shown, keeps the device awake a little past its end, alerts once at the end and stops`() =
        runTest {
            val end = start.plusSeconds(90)
            val setup = Setup(this, RestTimerState.Running(end, 90))
            assertEquals(listOf("running $end 90", "awake 100"), setup.host.events)

            advanceTimeBy(89_999)
            runCurrent()
            assertEquals(emptyList<RestTimerOptions>(), setup.host.alerts)

            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf(setup.options), setup.host.alerts)
            assertEquals(RestTimerState.Idle, setup.timer.current)
            assertEquals(
                listOf("running $end 90", "awake 100", "alert", "finished", "release", "stop"),
                setup.host.events,
            )

            // Nothing more happens afterwards.
            advanceTimeBy(600_000)
            runCurrent()
            assertEquals(1, setup.host.alerts.size)
        }

    @Test
    fun `pause lets the device sleep and shows the time left; resume counts on and alerts at the new end`() =
        runTest {
            val setup = Setup(this, RestTimerState.Running(start.plusSeconds(90), 90))
            advanceTimeBy(30_000)
            setup.control(RestTimerCommand.Pause)
            runCurrent()
            assertEquals(listOf("release", "paused 60000"), setup.host.events.takeLast(2))

            // Paused for ten minutes: nothing alerts, nothing ends.
            advanceTimeBy(600_000)
            runCurrent()
            assertEquals(RestTimerState.Paused(60_000, 90), setup.timer.current)

            setup.control(RestTimerCommand.Resume)
            runCurrent()
            val newEnd = start.plusSeconds(30 + 600 + 60)
            assertEquals(listOf("running $newEnd 90", "awake 70"), setup.host.events.takeLast(2))
            advanceTimeBy(60_000)
            runCurrent()
            assertEquals(1, setup.host.alerts.size)
        }

    @Test
    fun `a reset timer never alerts and the service stops`() =
        runTest {
            val setup = Setup(this, RestTimerState.Running(start.plusSeconds(90), 90))
            advanceTimeBy(45_000)
            setup.control(RestTimerCommand.Reset)
            runCurrent()
            advanceTimeBy(120_000)
            runCurrent()

            assertEquals(emptyList<RestTimerOptions>(), setup.host.alerts)
            assertEquals(listOf("release", "stop"), setup.host.events.takeLast(2))
        }

    @Test
    fun `a timer started again meanwhile alerts once, at its own end, not at the old one`() =
        runTest {
            val setup = Setup(this, RestTimerState.Running(start.plusSeconds(90), 90))
            advanceTimeBy(80_000)
            setup.control(RestTimerCommand.Start(60))
            runCurrent()

            advanceTimeBy(20_000)
            runCurrent()
            assertEquals("not at the old end", 0, setup.host.alerts.size)
            advanceTimeBy(40_000)
            runCurrent()
            assertEquals(1, setup.host.alerts.size)
        }

    @Test
    fun `a timer whose end passed while the app was not running is finished silently`() =
        runTest {
            val setup = Setup(this, RestTimerState.Running(start.minusSeconds(5), 90))

            assertEquals(RestTimerState.Idle, setup.timer.current)
            assertEquals(emptyList<RestTimerOptions>(), setup.host.alerts)
            assertEquals(listOf("release", "stop"), setup.host.events)
        }

    @Test
    fun `starting the service again while it waits changes nothing about the alert`() =
        runTest {
            val setup = Setup(this, RestTimerState.Running(start.plusSeconds(90), 90))
            repeat(3) {
                advanceTimeBy(20_000)
                setup.runner.onStart()
                runCurrent()
            }
            advanceTimeBy(30_000)
            runCurrent()

            assertEquals(1, setup.host.alerts.size)
            assertEquals(RestTimerState.Idle, setup.timer.current)
        }

    @Test
    fun `an idle timer stops the service at once, and again on each start`() =
        runTest {
            val setup = Setup(this, RestTimerState.Idle)
            setup.runner.onStart()
            runCurrent()

            assertEquals(listOf("release", "stop", "release", "stop"), setup.host.events)
        }
}
