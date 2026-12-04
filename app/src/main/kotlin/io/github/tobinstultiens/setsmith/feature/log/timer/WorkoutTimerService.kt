package io.github.tobinstultiens.setsmith.feature.log.timer

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime

/**
 * Keeps the running workout timer's notification up as a foreground service (LOG-10). It shows only: the timer is
 * the stored start in the database, and the elapsed time is always derived from it, so the service holds no state
 * worth keeping. Android may stop it (or the whole process) at any time; it is not restarted on its own
 * ([START_NOT_STICKY]), and after a reboot it does not come back by itself. [WorkoutTimerNotificationSync] starts it
 * again whenever the app is opened while a timer runs, and stops it when none does.
 *
 * Runs in the main process, like everything that touches stored data. Its type is "special use" (a user-started
 * timer: no other foreground service type fits, and the short-service type ends after a few minutes).
 */
class WorkoutTimerService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        commandReceived()
        val time = WorkoutTimerNotification.timeOf(intent)
        // Every start command goes to the foreground first, also a null intent or one without a start (the system can
        // redeliver one): a service started with startForegroundService that stops before this crashes the app.
        WorkoutTimerNotification.createChannel(this)
        ServiceCompat.startForeground(
            this,
            WorkoutTimerNotification.NOTIFICATION_ID,
            if (time != null) WorkoutTimerNotification.build(this, time) else placeholder(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
        // Only now, and only once every start asked for has been handled, may it stop (see [stop]).
        if (time == null || stopWhenStarted()) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    /** What is up for the instant a start without a timer is in the foreground; stopping the service takes it down. */
    private fun placeholder(): Notification =
        NotificationCompat
            .Builder(this, WorkoutTimerNotification.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle(getString(R.string.timer_notification_title))
            .setSilent(true)
            .build()

    internal companion object {
        /** Guards [pendingStarts] and [stopRequested]; the service and its callers share the main process. */
        private val lock = Any()

        /** Starts asked for with startForegroundService whose command has not yet reached the foreground. */
        private var pendingStarts = 0
        private var stopRequested = false

        /** Starts (or updates) the notification of the running [time]; only while the app is in the foreground. */
        fun start(
            context: Context,
            time: WorkoutTime,
        ) {
            synchronized(lock) {
                pendingStarts++
                stopRequested = false
            }
            ContextCompat.startForegroundService(
                context,
                WorkoutTimerNotification.putTime(Intent(context, WorkoutTimerService::class.java), time),
            )
        }

        /**
         * Takes the notification down; nothing happens if it is not up. A service that was asked to start but is not
         * yet in the foreground is never stopped from outside (that crashes the app): the stop is remembered and the
         * service carries it out itself once it has called startForeground.
         */
        fun stop(context: Context) {
            val deferred =
                synchronized(lock) {
                    (pendingStarts > 0).also { if (it) stopRequested = true }
                }
            if (!deferred) context.stopService(Intent(context, WorkoutTimerService::class.java))
        }

        /** Whether the service must stop now: a stop was asked for and no later start is still waiting. */
        private fun stopWhenStarted(): Boolean =
            synchronized(lock) { (pendingStarts == 0 && stopRequested).also { if (it) stopRequested = false } }

        private fun commandReceived() = synchronized(lock) { if (pendingStarts > 0) pendingStarts-- }

        /** Forgets all bookkeeping; for tests, as the state lives as long as the process. */
        fun reset() =
            synchronized(lock) {
                pendingStarts = 0
                stopRequested = false
            }
    }
}
