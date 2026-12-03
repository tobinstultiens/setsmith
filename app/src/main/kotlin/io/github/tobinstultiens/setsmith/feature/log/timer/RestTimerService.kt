package io.github.tobinstultiens.setsmith.feature.log.timer

import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerCommand
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.repository.RestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ControlRestTimerUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FinishRestTimerUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** What the rest timer's service takes from Hilt; tests give their own. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface RestTimerDependencies {
    fun restTimerState(): RestTimerStateRepository

    fun controlRestTimer(): ControlRestTimerUseCase

    fun finishRestTimer(): FinishRestTimerUseCase

    fun settings(): SettingsRepository

    fun clock(): Clock
}

/**
 * The rest timer's foreground service (TLS-01): while the timer runs or is paused it keeps the countdown notification
 * up, holds a partial wake lock until a little after the end while it runs, and alerts at the end ([RestTimerRunner]
 * decides; this class does the Android part). The timer itself is the stored state: the service holds nothing worth
 * keeping, and the notification's countdown is the system's chronometer.
 *
 * Every start calls `startForeground` first, with the state the intent carries, the notification shown last, or a
 * short placeholder; for a null or empty intent too. Only after that may it stop itself, so Android never finds a
 * started foreground service that did not go to the foreground. The actions of the notification (pause, resume, reset)
 * come here and go through [ControlRestTimerUseCase] like the panel's.
 *
 * Not restarted by Android ([START_NOT_STICKY]); `RestTimerSync` starts it again whenever the app is opened while a
 * timer runs or is paused. It runs whether or not the user allowed notifications: the wake lock and the alert do not
 * need them. Runs in the main process, like everything that touches stored data. Its type is "special use" (a
 * user-started timer: no other foreground service type fits, and the short-service type ends after a few minutes).
 */
open class RestTimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var runner: RestTimerRunner? = null
    private var lastShown: Notification? = null
    private var lastStartId = 0
    private var wakeLock: PowerManager.WakeLock? = null
    private val alert by lazy { RestTimerAlert(this) }

    /** Hilt's dependencies; a test overrides this with fakes. */
    internal open fun dependencies(): RestTimerDependencies =
        EntryPointAccessors.fromApplication(applicationContext, RestTimerDependencies::class.java)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        lastStartId = startId
        RestTimerNotification.createChannel(this)
        goForeground(notificationFor(RestTimerNotification.stateOf(intent)))
        val command =
            when (intent?.action) {
                RestTimerNotification.ACTION_PAUSE -> RestTimerCommand.Pause
                RestTimerNotification.ACTION_RESUME -> RestTimerCommand.Resume
                RestTimerNotification.ACTION_RESET -> RestTimerCommand.Reset
                else -> null
            }
        val follower = runner ?: startRunner()
        scope.launch {
            if (command != null) dependencies().controlRestTimer()(command)
            follower.onStart()
        }
        return START_NOT_STICKY
    }

    private fun startRunner(): RestTimerRunner {
        val deps = dependencies()
        val created =
            RestTimerRunner(
                states = deps.restTimerState().state,
                finish = { end -> deps.finishRestTimer()(end) },
                options = { deps.settings().restTimerOptions.first() },
                clock = deps.clock(),
                host = Host(),
            )
        runner = created
        scope.launch { created.run() }
        return created
    }

    private fun notificationFor(snapshot: RestTimerState?): Notification =
        when (snapshot) {
            is RestTimerState.Running -> RestTimerNotification.running(this, snapshot.end, snapshot.durationSeconds)
            is RestTimerState.Paused -> RestTimerNotification.paused(this, Duration.ofMillis(snapshot.remainingMillis))
            else -> lastShown ?: RestTimerNotification.waiting(this)
        }

    private fun goForeground(notification: Notification) {
        lastShown = notification
        ServiceCompat.startForeground(
            this,
            RestTimerNotification.NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    /** The Android side of [RestTimerRunner]. */
    private inner class Host : RestTimerHost {
        override fun showRunning(
            end: Instant,
            durationSeconds: Long,
        ) {
            cancelFinished()
            goForeground(RestTimerNotification.running(this@RestTimerService, end, durationSeconds))
        }

        override fun showPaused(remaining: Duration) {
            cancelFinished()
            goForeground(RestTimerNotification.paused(this@RestTimerService, remaining))
        }

        override fun keepAwake(duration: Duration) {
            releaseWakeLock()
            val power = getSystemService(PowerManager::class.java) ?: return
            wakeLock =
                power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
                    setReferenceCounted(false)
                    acquire(duration.toMillis())
                }
        }

        override fun releaseAwake() = releaseWakeLock()

        override fun alert(options: RestTimerOptions) = alert.play(options)

        @SuppressLint("MissingPermission") // Checked: without the permission nothing is shown.
        override fun showFinished() {
            val notifications = NotificationManagerCompat.from(this@RestTimerService)
            if (notifications.areNotificationsEnabled()) {
                val finished = RestTimerNotification.finished(this@RestTimerService)
                notifications.notify(RestTimerNotification.FINISHED_ID, finished)
            }
        }

        override fun stop() {
            ServiceCompat.stopForeground(this@RestTimerService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf(lastStartId)
        }

        private fun cancelFinished() =
            NotificationManagerCompat.from(this@RestTimerService).cancel(RestTimerNotification.FINISHED_ID)
    }

    internal companion object {
        private const val WAKE_LOCK_TAG = "setsmith:rest_timer"

        /**
         * Starts the service for a running or paused [state] (or brings it up to date); only while the app is in the
         * foreground, as Android allows.
         */
        fun start(
            context: Context,
            state: RestTimerState,
        ) {
            ContextCompat.startForegroundService(
                context,
                RestTimerNotification.putState(
                    Intent(context, RestTimerService::class.java).setAction(RestTimerNotification.ACTION_SHOW),
                    state,
                ),
            )
        }
    }
}
