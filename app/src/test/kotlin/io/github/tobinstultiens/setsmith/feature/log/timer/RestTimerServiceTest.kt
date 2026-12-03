package io.github.tobinstultiens.setsmith.feature.log.timer

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ControlRestTimerUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FinishRestTimerUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.shadows.ShadowPowerManager
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * The rest timer's foreground service (TLS-01) on Robolectric, with fakes for what it takes from Hilt: it always goes
 * to the foreground before it may stop itself (a null or empty intent too), shows the countdown from the stored end,
 * applies the notification's actions to the stored timer, holds a wake lock only while the timer runs, and at the end
 * leaves one "Rest over" notification and stops.
 */
@RunWith(RobolectricTestRunner::class)
class RestTimerServiceTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val clock = MutableClock(Instant.parse("2026-12-03T18:00:00Z"))
    private val timer = FakeRestTimerStateRepository()
    private val settings =
        FakeSettingsRepository(initialRestTimerOptions = RestTimerOptions(vibrate = false, beep = false))

    /** Until completed, the service cannot read the stored timer yet: what it does before that is what it does first. */
    private var storeReady = CompletableDeferred(Unit)

    /** The service with the test's fakes instead of Hilt's. */
    class TestRestTimerService : RestTimerService() {
        override fun dependencies(): RestTimerDependencies = checkNotNull(deps)
    }

    @Before
    fun setUp() {
        deps =
            object : RestTimerDependencies {
                override fun restTimerState(): RestTimerStateRepository =
                    object : RestTimerStateRepository by timer {
                        override val state: Flow<RestTimerState> =
                            flow {
                                storeReady.await()
                                emitAll(timer.state)
                            }
                    }

                override fun controlRestTimer() = ControlRestTimerUseCase(timer, clock)

                override fun finishRestTimer() = FinishRestTimerUseCase(timer, clock)

                override fun settings(): SettingsRepository = settings

                override fun clock(): Clock = clock
            }
    }

    @After
    fun tearDown() {
        deps = null
    }

    private fun controller(intent: Intent?): ServiceController<TestRestTimerService> =
        Robolectric.buildService(TestRestTimerService::class.java, intent).create()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun showIntent(state: RestTimerState) =
        RestTimerNotification.putState(
            Intent(context, TestRestTimerService::class.java).setAction(RestTimerNotification.ACTION_SHOW),
            state,
        )

    private fun foreground(service: RestTimerService): Notification =
        checkNotNull(shadowOf(service).lastForegroundNotification) { "the service is in the foreground" }

    private fun wakeLock(): PowerManager.WakeLock? = ShadowPowerManager.getLatestWakeLock()

    @Test
    fun `a null intent goes to the foreground first and then stops, as the timer is idle`() {
        storeReady = CompletableDeferred()
        val controller = controller(null)
        controller.startCommand(0, 1)

        assertNotNull("in the foreground before anything else", shadowOf(controller.get()).lastForegroundNotification)
        assertEquals(RestTimerNotification.NOTIFICATION_ID, shadowOf(controller.get()).lastForegroundNotificationId)
        assertFalse(shadowOf(controller.get()).isStoppedBySelf)
        storeReady.complete(Unit)
        idle()
        assertTrue(shadowOf(controller.get()).isStoppedBySelf)
        assertTrue(shadowOf(controller.get()).isForegroundStopped)
    }

    @Test
    fun `an empty intent and an action on an idle timer do the same`() {
        for (intent in listOf(Intent(), Intent(RestTimerNotification.ACTION_PAUSE))) {
            storeReady = CompletableDeferred()
            val controller = controller(intent)
            controller.startCommand(0, 1)
            assertNotNull(shadowOf(controller.get()).lastForegroundNotification)
            storeReady.complete(Unit)
            idle()
            assertTrue(shadowOf(controller.get()).isStoppedBySelf)
            controller.destroy()
        }
        assertEquals(RestTimerState.Idle, timer.current)
    }

    @Test
    fun `a running timer shows a countdown to its end with Pause and Reset, on the lock screen, and keeps awake`() {
        val running = RestTimerState.Running(clock.instant().plusSeconds(90), 90)
        timer.put(running)
        val controller = controller(showIntent(running))
        controller.startCommand(0, 1)
        idle()

        val notification = foreground(controller.get())
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals(RestTimerNotification.CHANNEL_ID, notification.channelId)
        assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
        assertTrue(notification.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(notification.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        // The chronometer rounds down; counting to just under a second later shows what the app shows.
        assertEquals(running.end.toEpochMilli() + 999, notification.`when`)
        assertEquals(listOf("Pause", "Reset"), notification.actions.map { it.title.toString() })
        assertFalse(shadowOf(controller.get()).isStoppedBySelf)
        val lock = checkNotNull(wakeLock())
        assertTrue(lock.isHeld)

        val channel = notifications.getNotificationChannel(RestTimerNotification.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
        assertNull("no sound of its own", channel.sound)
        assertFalse(channel.shouldVibrate())
        assertEquals("Rest timer", channel.name)
        // Separate from the workout timer's.
        assertTrue(RestTimerNotification.NOTIFICATION_ID != WorkoutTimerNotification.NOTIFICATION_ID)
        assertTrue(RestTimerNotification.CHANNEL_ID != WorkoutTimerNotification.CHANNEL_ID)
    }

    @Test
    fun `the notification's Pause, Resume and Reset act on the stored timer`() {
        val running = RestTimerState.Running(clock.instant().plusSeconds(90), 90)
        timer.put(running)
        val controller = controller(showIntent(running))
        controller.startCommand(0, 1)
        idle()

        clock.advance(Duration.ofSeconds(30))
        controller.withIntent(Intent(RestTimerNotification.ACTION_PAUSE)).startCommand(0, 2)
        idle()
        assertEquals(RestTimerState.Paused(60_000, 90), timer.current)
        val paused = foreground(controller.get())
        assertEquals("Rest paused", paused.extras.getCharSequence(Notification.EXTRA_TITLE))
        assertEquals("1:00 left", paused.extras.getCharSequence(Notification.EXTRA_TEXT))
        assertEquals(listOf("Resume", "Reset"), paused.actions.map { it.title.toString() })
        assertFalse("no wake lock while paused", checkNotNull(wakeLock()).isHeld)

        controller.withIntent(Intent(RestTimerNotification.ACTION_RESUME)).startCommand(0, 3)
        idle()
        assertEquals(RestTimerState.Running(clock.instant().plusSeconds(60), 90), timer.current)
        assertTrue(checkNotNull(wakeLock()).isHeld)

        controller.withIntent(Intent(RestTimerNotification.ACTION_RESET)).startCommand(0, 4)
        idle()
        assertEquals(RestTimerState.Idle, timer.current)
        assertTrue(shadowOf(controller.get()).isStoppedBySelf)
        assertFalse(checkNotNull(wakeLock()).isHeld)
    }

    @Test
    fun `at the end the countdown goes, one Rest over notification stays and the service stops`() {
        shadowOf(notifications).setNotificationsEnabled(true)
        val running = RestTimerState.Running(clock.instant().plusSeconds(5), 5)
        timer.put(running)
        val controller = controller(showIntent(running))
        controller.startCommand(0, 1)
        idle()

        clock.advance(Duration.ofSeconds(5))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))

        assertEquals(RestTimerState.Idle, timer.current)
        assertTrue(shadowOf(controller.get()).isStoppedBySelf)
        assertFalse(checkNotNull(wakeLock()).isHeld)
        val finished = shadowOf(notifications).getNotification(RestTimerNotification.FINISHED_ID)
        assertNotNull(finished)
        assertEquals("Rest over", finished.extras.getCharSequence(Notification.EXTRA_TITLE))
        assertTrue("can be swiped away", finished.flags and Notification.FLAG_ONGOING_EVENT == 0)
        assertTrue(finished.flags and Notification.FLAG_AUTO_CANCEL != 0)
        assertEquals(RestTimerNotification.FINISHED_TIMEOUT_MILLIS, finished.timeoutAfter)
    }

    @Test
    fun `without the notification permission the timer still ends and nothing is posted`() {
        shadowOf(notifications).setNotificationsEnabled(false)
        val running = RestTimerState.Running(clock.instant().plusSeconds(5), 5)
        timer.put(running)
        val controller = controller(showIntent(running))
        controller.startCommand(0, 1)
        idle()

        clock.advance(Duration.ofSeconds(5))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))

        assertEquals(RestTimerState.Idle, timer.current)
        assertNull(shadowOf(notifications).getNotification(RestTimerNotification.FINISHED_ID))
        assertTrue(shadowOf(controller.get()).isStoppedBySelf)
    }

    @Test
    fun `the state travels in the intent and back`() {
        val running = RestTimerState.Running(Instant.parse("2026-12-03T18:01:30.250Z"), 90)
        val paused = RestTimerState.Paused(42_000, 120)
        assertEquals(running, RestTimerNotification.stateOf(RestTimerNotification.putState(Intent(), running)))
        assertEquals(paused, RestTimerNotification.stateOf(RestTimerNotification.putState(Intent(), paused)))
        assertNull(RestTimerNotification.stateOf(RestTimerNotification.putState(Intent(), RestTimerState.Idle)))
        assertNull(RestTimerNotification.stateOf(null))
        assertNull(RestTimerNotification.stateOf(Intent(RestTimerNotification.ACTION_PAUSE)))
    }

    private companion object {
        var deps: RestTimerDependencies? = null
    }
}
