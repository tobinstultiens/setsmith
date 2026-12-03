package io.github.tobinstultiens.setsmith.feature.log.timer

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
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
        val time = WorkoutTimerNotification.timeOf(intent)
        if (time == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        WorkoutTimerNotification.createChannel(this)
        ServiceCompat.startForeground(
            this,
            WorkoutTimerNotification.NOTIFICATION_ID,
            WorkoutTimerNotification.build(this, time),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
        return START_NOT_STICKY
    }

    internal companion object {
        /** Starts (or updates) the notification of the running [time]; only while the app is in the foreground. */
        fun start(
            context: Context,
            time: WorkoutTime,
        ) {
            ContextCompat.startForegroundService(
                context,
                WorkoutTimerNotification.putTime(Intent(context, WorkoutTimerService::class.java), time),
            )
        }

        /** Takes the notification down; nothing happens if it is not up. */
        fun stop(context: Context) {
            context.stopService(Intent(context, WorkoutTimerService::class.java))
        }
    }
}
