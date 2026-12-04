package io.github.tobinstultiens.setsmith.feature.log.timer

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Looper
import android.provider.Settings
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.MainActivity
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.StopWorkoutTimerUseCase
import io.github.tobinstultiens.setsmith.feature.data.RestartActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowService
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The workout timer's notification (LOG-10) on Robolectric: its own silent channel, ongoing, the system chronometer
 * counting from the stored start, a Stop action that writes the end through the same use case as the home screen's
 * Stop (also in a process started just for it), a tap that opens today, and no notification without permission.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [OrderRecordingShadowService::class])
class WorkoutTimerNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val date = LocalDate.of(2026, 12, 2)
    private val running = WorkoutTime(date, TimePoint(Instant.parse("2026-12-02T17:05:00.250Z"), ZoneOffset.ofHours(1)))
    private val notifications = context.getSystemService(NotificationManager::class.java)

    private fun startService(time: WorkoutTime = running): WorkoutTimerService {
        val intent = WorkoutTimerNotification.putTime(Intent(context, WorkoutTimerService::class.java), time)
        return Robolectric
            .buildService(WorkoutTimerService::class.java, intent)
            .create()
            .startCommand(0, 1)
            .get()
    }

    private fun startCommand(intent: Intent?): WorkoutTimerService =
        Robolectric
            .buildService(WorkoutTimerService::class.java, intent)
            .create()
            .startCommand(0, 1)
            .get()

    private fun assertWentToForegroundThenStopped(service: WorkoutTimerService) {
        val calls = (shadowOf(service) as OrderRecordingShadowService).calls
        assertEquals(listOf("startForeground", "stopSelf"), calls)
        assertTrue("the service stopped itself", shadowOf(service).isStoppedBySelf)
    }

    @Before
    fun forgetEarlierStarts() = WorkoutTimerService.reset()

    private fun foregroundNotification(service: WorkoutTimerService): Notification =
        checkNotNull(shadowOf(service).lastForegroundNotification) { "the service is in the foreground" }

    @Test
    fun `the service shows an ongoing, silent notification on its own low-importance channel`() {
        val service = startService()

        val notification = foregroundNotification(service)
        assertEquals(WorkoutTimerNotification.NOTIFICATION_ID, shadowOf(service).lastForegroundNotificationId)
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals(WorkoutTimerNotification.CHANNEL_ID, notification.channelId)
        val channel = notifications.getNotificationChannel(WorkoutTimerNotification.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertNull("silent", channel.sound)
        assertEquals("Workout timer", channel.name)
        assertEquals("Workout running", notification.extras.getCharSequence(Notification.EXTRA_TITLE))
    }

    @Test
    fun `the system chronometer counts from the stored start, so nothing in the app counts`() {
        val notification = foregroundNotification(startService())

        assertTrue(notification.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(running.start.instant.toEpochMilli(), notification.`when`)
        // The start as the user saw it (18:05 at +01:00, in the 12 hour format the test device has), and the day.
        val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertEquals("Started at 6:05 PM, Dec 2, 2026", text.replace('\u202F', ' ').replace('\u00A0', ' '))
    }

    @Test
    fun `the start follows the device's 24 hour setting`() {
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")

        val notification = foregroundNotification(startService())

        assertEquals(
            "Started at 18:05, Dec 2, 2026",
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString(),
        )
    }

    @Test
    fun `a tap opens the app on today`() {
        val notification = foregroundNotification(startService())

        val opened = shadowOf(notification.contentIntent).savedIntent
        assertEquals(ComponentName(context, MainActivity::class.java), opened.component)
        assertTrue(opened.getBooleanExtra(WorkoutTimerNotification.EXTRA_OPEN_TODAY, false))
    }

    @Test
    fun `its Stop action writes the end through the stop use case and takes the notification down`() {
        val notification = foregroundNotification(startService())
        val action = notification.actions.single()
        assertEquals("Stop", action.title.toString())
        val stopIntent = shadowOf(action.actionIntent).savedIntent
        assertEquals(ComponentName(context, WorkoutTimerStopReceiver::class.java), stopIntent.component)
        assertTrue("a broadcast to the app's own receiver", shadowOf(action.actionIntent).isBroadcast)

        // As in a process started just for the broadcast: nothing but storage and the clock.
        val times = FakeWorkoutTimeRepository().apply { put(running) }
        val clock = MutableClock(running.start.instant.plus(Duration.ofMinutes(50)), ZoneOffset.ofHours(1))
        val stopper = WorkoutTimerStopper(StopWorkoutTimerUseCase(times, clock), Dispatchers.Unconfined)

        val stopped = runBlocking { stopper.stopNow(context, stopIntent) }

        assertTrue(stopped)
        assertEquals(TimePoint.now(clock), times.all.single().end)
        assertEquals(WorkoutTimerService::class.java.name, shadowOf(context).nextStoppedService.component?.className)
    }

    @Test
    fun `a Stop after the timer was already stopped writes nothing and still takes the notification down`() {
        val ended = running.copy(end = TimePoint(Instant.parse("2026-12-02T18:00:00Z"), ZoneOffset.ofHours(1)))
        val times = FakeWorkoutTimeRepository().apply { put(ended) }
        val clock = MutableClock(Instant.parse("2026-12-02T19:00:00Z"))
        val stopper = WorkoutTimerStopper(StopWorkoutTimerUseCase(times, clock), Dispatchers.Unconfined)
        val stopIntent =
            WorkoutTimerNotification.putTime(
                Intent(context, WorkoutTimerStopReceiver::class.java),
                running,
            )

        var done = false
        stopper.stopAsync(context, stopIntent) { done = true }

        assertTrue(done)
        assertEquals(listOf(ended), times.all)
        assertNotNull(shadowOf(context).nextStoppedService)
    }

    @Test
    fun `an intent without a timer goes to the foreground first and only then stops the service`() {
        val service = startCommand(Intent(context, WorkoutTimerService::class.java))

        assertEquals(WorkoutTimerNotification.NOTIFICATION_ID, shadowOf(service).lastForegroundNotificationId)
        assertTrue(shadowOf(service).isStoppedBySelf)
        assertWentToForegroundThenStopped(service)
    }

    @Test
    fun `a null intent goes to the foreground first and only then stops the service`() {
        val service = startCommand(null)

        assertEquals(WorkoutTimerNotification.NOTIFICATION_ID, shadowOf(service).lastForegroundNotificationId)
        assertTrue(shadowOf(service).isStoppedBySelf)
        assertWentToForegroundThenStopped(service)
    }

    @Test
    fun `a stop right after a start waits for the foreground and is then carried out by the service`() {
        val intent = WorkoutTimerNotification.putTime(Intent(context, WorkoutTimerService::class.java), running)
        val controller = Robolectric.buildService(WorkoutTimerService::class.java, intent).create()

        WorkoutTimerService.start(context, running)
        WorkoutTimerService.stop(context)

        assertEquals(WorkoutTimerService::class.java.name, shadowOf(context).nextStartedService.component?.className)
        assertNull("not stopped from outside before it has started", shadowOf(context).nextStoppedService)

        val service = controller.startCommand(0, 1).get()

        assertEquals(WorkoutTimerNotification.NOTIFICATION_ID, shadowOf(service).lastForegroundNotificationId)
        assertTrue(shadowOf(service).isStoppedBySelf)
        assertWentToForegroundThenStopped(service)
    }

    @Test
    fun `a stop followed by a newer start leaves the service running`() {
        val intent = WorkoutTimerNotification.putTime(Intent(context, WorkoutTimerService::class.java), running)
        val controller = Robolectric.buildService(WorkoutTimerService::class.java, intent).create()

        WorkoutTimerService.start(context, running)
        WorkoutTimerService.stop(context)
        WorkoutTimerService.start(context, running)
        val service = controller.startCommand(0, 1).startCommand(0, 2).get()

        assertFalse(shadowOf(service).isStoppedBySelf)
        assertNull(shadowOf(context).nextStoppedService)
    }

    @Test
    fun `a stop with no start waiting stops the service at once`() {
        WorkoutTimerService.stop(context)

        assertNotNull(shadowOf(context).nextStoppedService)
    }

    @Test
    fun `while the app is in front, a running timer starts the service and none stops it`() {
        val times = FakeWorkoutTimeRepository()
        val owner = TestOwner()
        WorkoutTimerNotificationSync(context, times).follow(owner)
        owner.registry.currentState = Lifecycle.State.RESUMED
        shadowOf(Looper.getMainLooper()).idle()
        assertNotNull("nothing runs: the service is stopped", shadowOf(context).nextStoppedService)

        times.put(running)
        shadowOf(Looper.getMainLooper()).idle()

        val started = checkNotNull(shadowOf(context).nextStartedService)
        assertEquals(WorkoutTimerService::class.java.name, started.component?.className)
        assertEquals(running, WorkoutTimerNotification.timeOf(started))
        startService() // the service gets to the foreground, so that a stop reaches it directly

        times.put(running.copy(end = TimePoint(Instant.parse("2026-12-02T18:00:00Z"), ZoneOffset.ofHours(1))))
        shadowOf(Looper.getMainLooper()).idle()
        assertNotNull(shadowOf(context).nextStoppedService)
    }

    @Test
    fun `without notification permission no notification is shown and the timer is left alone`() {
        shadowOf(notifications).setNotificationsEnabled(false)
        val sync = WorkoutTimerNotificationSync(context, FakeWorkoutTimeRepository())

        sync.show(running)

        assertNull(shadowOf(context).nextStartedService)
        assertNotNull(shadowOf(context).nextStoppedService)
    }

    @Test
    fun `the service and the receiver run in the main process, the restart activity in its own`() {
        val packageManager = context.packageManager
        val service = packageManager.getServiceInfo(ComponentName(context, WorkoutTimerService::class.java), 0)
        val receiver = packageManager.getReceiverInfo(ComponentName(context, WorkoutTimerStopReceiver::class.java), 0)
        val restart = packageManager.getActivityInfo(ComponentName(context, RestartActivity::class.java), 0)

        assertEquals(context.packageName, service.processName)
        assertEquals(context.packageName, receiver.processName)
        assertEquals("${context.packageName}:restart", restart.processName)
        assertFalse(service.exported)
        assertFalse(receiver.exported)
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, service.foregroundServiceType)
    }

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }
}

/** Records the order in which a service goes to the foreground and stops itself; Robolectric keeps only the result. */
@Implements(Service::class)
class OrderRecordingShadowService : ShadowService() {
    val calls = mutableListOf<String>()

    @Implementation
    override fun startForeground(
        id: Int,
        notification: Notification,
        foregroundServiceType: Int,
    ) {
        calls += "startForeground"
        super.startForeground(id, notification, foregroundServiceType)
    }

    @Implementation
    override fun stopSelf() {
        calls += "stopSelf"
        super.stopSelf()
    }
}
