package io.github.tobinstultiens.setsmith.feature.log.timer

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.FinishRestTimerUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Instant

/**
 * The app brings the rest timer's service up while the timer runs or is paused (TLS-01), with the state in the intent;
 * a timer whose end passed while the app was not running is finished silently, without a service.
 */
@RunWith(RobolectricTestRunner::class)
class RestTimerSyncTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val clock = MutableClock(Instant.parse("2026-12-03T18:00:00Z"))

    private fun sync(timer: FakeRestTimerStateRepository) =
        RestTimerSync(context, timer, FinishRestTimerUseCase(timer, clock), clock)

    @Test
    fun `a running or paused timer starts the service with its state`() =
        runBlocking {
            val states =
                listOf(RestTimerState.Running(clock.instant().plusSeconds(90), 90), RestTimerState.Paused(5_000, 90))
            for (state in states) {
                val timer = FakeRestTimerStateRepository(state)
                sync(timer).show(state)

                val started = checkNotNull(shadowOf(context).nextStartedService)
                assertEquals(RestTimerService::class.java.name, started.component?.className)
                assertEquals(RestTimerNotification.ACTION_SHOW, started.action)
                assertEquals(state, RestTimerNotification.stateOf(started))
            }
        }

    @Test
    fun `a timer that ended while the app was not running is finished without a service and without an alert`() =
        runBlocking {
            val ended = RestTimerState.Running(clock.instant().minusSeconds(30), 90)
            val timer = FakeRestTimerStateRepository(ended)
            sync(timer).show(ended)

            assertEquals(RestTimerState.Idle, timer.current)
            assertNull(shadowOf(context).nextStartedService)
        }

    @Test
    fun `an idle timer starts nothing`() =
        runBlocking {
            sync(FakeRestTimerStateRepository()).show(RestTimerState.Idle)

            assertNull(shadowOf(context).nextStartedService)
        }
}
