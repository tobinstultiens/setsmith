package io.github.tobinstultiens.setsmith.feature.log.timer

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps the timer's notification in step with the stored timers (LOG-10) while the app is in the foreground: up
 * while a timer runs and notifications may be shown, down otherwise. Starting the foreground service is only allowed
 * from the foreground, so this runs while the activity is resumed: when the user starts a timer, when a set saved on
 * the Track tab starts it, and whenever the app is opened (again) while one runs, after the process was killed or the
 * device restarted. Resumed rather than started, so the answer to the permission question (a dialog that pauses the
 * activity) is followed at once. Without notification permission nothing is shown and the timer works the same.
 */
class WorkoutTimerNotificationSync
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val times: WorkoutTimeRepository,
    ) {
        /** Follows the running timers while [owner] is resumed. */
        fun follow(owner: LifecycleOwner) {
            owner.lifecycleScope.launch {
                owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    times.observeRunningWorkoutTimes().collect { running -> show(running.firstOrNull()) }
                }
            }
        }

        /** Shows [running] in the notification, or takes the notification down when it is null. */
        internal fun show(running: WorkoutTime?) {
            if (running != null && NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                WorkoutTimerService.start(context, running)
            } else {
                WorkoutTimerService.stop(context)
            }
        }
    }
