package io.github.tobinstultiens.setsmith.feature.log.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.usecase.StopWorkoutTimerUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The notification's "Stop" (LOG-10). Not exported: only the notification's own pending intent reaches it. It also
 * works when the process was started just for it (the app was killed while the notification stayed up): Hilt and
 * the database come up in the main process as for any other start.
 */
@AndroidEntryPoint
class WorkoutTimerStopReceiver : BroadcastReceiver() {
    @Inject
    lateinit var stopper: WorkoutTimerStopper

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val pending = goAsync()
        stopper.stopAsync(context.applicationContext, intent) { pending.finish() }
    }
}

/**
 * Stops the timer the stop intent names through [StopWorkoutTimerUseCase], the same use case as the home screen's
 * "Stop", then takes the notification down, also when the timer was already stopped elsewhere.
 */
class WorkoutTimerStopper
    @Inject
    constructor(
        private val stop: StopWorkoutTimerUseCase,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) {
        /** Runs [stopNow] off the main thread and calls [done] when it has finished, whatever happened. */
        fun stopAsync(
            context: Context,
            intent: Intent,
            done: () -> Unit,
        ) {
            CoroutineScope(ioDispatcher).launch {
                try {
                    stopNow(context, intent)
                } finally {
                    done()
                }
            }
        }

        /** Returns whether a running timer was stopped. */
        suspend fun stopNow(
            context: Context,
            intent: Intent,
        ): Boolean {
            try {
                val date = WorkoutTimerNotification.dateOf(intent) ?: return false
                return stop(date)
            } finally {
                WorkoutTimerService.stop(context)
                NotificationManagerCompat.from(context).cancel(WorkoutTimerNotification.NOTIFICATION_ID)
            }
        }
    }
