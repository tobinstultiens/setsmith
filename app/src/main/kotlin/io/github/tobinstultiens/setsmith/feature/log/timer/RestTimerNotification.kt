package io.github.tobinstultiens.setsmith.feature.log.timer

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.tobinstultiens.setsmith.MainActivity
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.shared.formatRestRemaining
import io.github.tobinstultiens.setsmith.shared.formatRestTime
import java.time.Duration
import java.time.Instant

/**
 * The notifications of the rest timer (TLS-01), on a channel and with ids of their own, apart from the workout
 * timer's, so both can show at once.
 *
 * - While it runs: an ongoing notification whose countdown the system's chronometer shows from the stored end, so
 *   nothing in the app counts or writes for it, with "Pause" and "Reset". Visible on the lock screen.
 * - While it is paused: the time left, with "Resume" and "Reset".
 * - At the end: the ongoing one goes, and one "Rest over" notification is left that the user can swipe away; it goes by
 *   itself after [FINISHED_TIMEOUT_MILLIS] or when the timer is started again.
 *
 * The channel makes no sound and does not vibrate: the alert at the end is the timer's own (vibration and beep with
 * their options, `RestTimerAlert`), the same with or without the notification permission.
 */
internal object RestTimerNotification {
    const val CHANNEL_ID = "rest_timer"
    const val NOTIFICATION_ID = 3
    const val FINISHED_ID = 4

    const val ACTION_SHOW = "io.github.tobinstultiens.setsmith.rest_timer.SHOW"
    const val ACTION_PAUSE = "io.github.tobinstultiens.setsmith.rest_timer.PAUSE"
    const val ACTION_RESUME = "io.github.tobinstultiens.setsmith.rest_timer.RESUME"
    const val ACTION_RESET = "io.github.tobinstultiens.setsmith.rest_timer.RESET"

    /** How long the "Rest over" notification stays if nobody swipes it away: ten minutes. */
    const val FINISHED_TIMEOUT_MILLIS = 10 * 60 * 1000L

    /**
     * The system's chronometer counts down in whole seconds rounded down; the timer shows them rounded up
     * (`RestTimerRules.displaySeconds`). Counting to a moment just under a second later shows the same second as the
     * app at every moment.
     */
    private const val CHRONOMETER_ROUNDING_MILLIS = 999L

    private const val EXTRA_KIND = "rest_timer_kind"
    private const val EXTRA_END_MILLIS = "rest_timer_end_ms"
    private const val EXTRA_REMAINING_MILLIS = "rest_timer_remaining_ms"
    private const val EXTRA_DURATION = "rest_timer_duration_s"
    private const val KIND_RUNNING = "running"
    private const val KIND_PAUSED = "paused"
    private const val OPEN_REQUEST = 30
    private const val PAUSE_REQUEST = 31
    private const val RESUME_REQUEST = 32
    private const val RESET_REQUEST = 33

    /**
     * Its own channel. Default importance (not low), so it is shown on the lock screen like any other notification and
     * not hidden as a silent one; no sound and no vibration of its own, no badge.
     */
    fun createChannel(context: Context) {
        NotificationManagerCompat.from(context).createNotificationChannel(
            NotificationChannelCompat
                .Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.rest_timer_notification_channel))
                .setDescription(context.getString(R.string.rest_timer_notification_channel_description))
                .setShowBadge(false)
                .setSound(null, null)
                .setVibrationEnabled(false)
                .setLightsEnabled(false)
                .build(),
        )
    }

    /** Puts a running or paused [state] into [intent], so the service can show it before it has read the store. */
    fun putState(
        intent: Intent,
        state: RestTimerState,
    ): Intent =
        when (state) {
            RestTimerState.Idle -> {
                intent
            }

            is RestTimerState.Running -> {
                intent
                    .putExtra(EXTRA_KIND, KIND_RUNNING)
                    .putExtra(EXTRA_END_MILLIS, state.end.toEpochMilli())
                    .putExtra(EXTRA_DURATION, state.durationSeconds)
            }

            is RestTimerState.Paused -> {
                intent
                    .putExtra(EXTRA_KIND, KIND_PAUSED)
                    .putExtra(EXTRA_REMAINING_MILLIS, state.remainingMillis)
                    .putExtra(EXTRA_DURATION, state.durationSeconds)
            }
        }

    /** The state [putState] put into [intent], or null if it holds none (an action, or no intent at all). */
    fun stateOf(intent: Intent?): RestTimerState? {
        if (intent == null || !intent.hasExtra(EXTRA_DURATION)) return null
        val duration = intent.getLongExtra(EXTRA_DURATION, 0)
        return when (intent.getStringExtra(EXTRA_KIND)) {
            KIND_RUNNING -> {
                intent
                    .takeIf { it.hasExtra(EXTRA_END_MILLIS) }
                    ?.let {
                        val end = Instant.ofEpochMilli(it.getLongExtra(EXTRA_END_MILLIS, 0))
                        RestTimerState.Running(end, duration)
                    }
            }

            KIND_PAUSED -> {
                intent
                    .takeIf { it.hasExtra(EXTRA_REMAINING_MILLIS) }
                    ?.let { RestTimerState.Paused(it.getLongExtra(EXTRA_REMAINING_MILLIS, 0), duration) }
            }

            else -> {
                null
            }
        }
    }

    /** The countdown to [end] of a timer started with [durationSeconds], with "Pause" and "Reset". */
    fun running(
        context: Context,
        end: Instant,
        durationSeconds: Long,
    ): Notification =
        ongoing(context)
            .setContentTitle(context.getString(R.string.rest_timer_notification_title))
            .setContentText(
                context.getString(
                    R.string.rest_timer_notification_running,
                    formatRestTime(durationSeconds, locale(context)),
                ),
            ).setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(end.toEpochMilli() + CHRONOMETER_ROUNDING_MILLIS)
            .addAction(0, context.getString(R.string.rest_timer_notification_pause), action(context, ACTION_PAUSE))
            .addAction(0, context.getString(R.string.rest_timer_notification_reset), action(context, ACTION_RESET))
            .build()

    /** A paused timer with [remaining] to go, with "Resume" and "Reset". */
    fun paused(
        context: Context,
        remaining: Duration,
    ): Notification =
        ongoing(context)
            .setContentTitle(context.getString(R.string.rest_timer_notification_paused_title))
            .setContentText(
                context.getString(
                    R.string.rest_timer_notification_paused,
                    formatRestRemaining(remaining, locale(context)),
                ),
            ).setShowWhen(false)
            .addAction(0, context.getString(R.string.rest_timer_notification_resume), action(context, ACTION_RESUME))
            .addAction(0, context.getString(R.string.rest_timer_notification_reset), action(context, ACTION_RESET))
            .build()

    /**
     * What the service shows for the moment it has to be in the foreground before it has read the stored timer (an
     * action whose intent holds no state); replaced or taken down as soon as it has.
     */
    fun waiting(context: Context): Notification =
        ongoing(context)
            .setContentTitle(context.getString(R.string.rest_timer_notification_waiting))
            .setShowWhen(false)
            .build()

    /** "Rest over": not ongoing, goes when tapped or swiped away, or by itself after [FINISHED_TIMEOUT_MILLIS]. */
    fun finished(context: Context): Notification =
        NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_rest)
            .setContentTitle(context.getString(R.string.rest_timer_notification_finished_title))
            .setContentText(context.getString(R.string.rest_timer_notification_finished_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setTimeoutAfter(FINISHED_TIMEOUT_MILLIS)
            .setContentIntent(open(context))
            .build()

    private fun ongoing(context: Context): NotificationCompat.Builder =
        NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_rest)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open(context))

    private fun locale(context: Context) = context.resources.configuration.locales[0]

    /** A tap opens the app where the user left it, as the launcher does. */
    private fun open(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            OPEN_REQUEST,
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /**
     * An action goes straight to the service, which may be started from it (a tap on a notification lets an app start
     * a foreground service from the background). It carries no state: the service applies it to the stored one.
     */
    private fun action(
        context: Context,
        action: String,
    ): PendingIntent =
        PendingIntent.getForegroundService(
            context,
            when (action) {
                ACTION_PAUSE -> PAUSE_REQUEST
                ACTION_RESUME -> RESUME_REQUEST
                else -> RESET_REQUEST
            },
            Intent(context, RestTimerService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
