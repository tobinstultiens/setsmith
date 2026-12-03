package io.github.tobinstultiens.setsmith.feature.log.timer

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.tobinstultiens.setsmith.MainActivity
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.shared.timeOfDayFormatter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The ongoing notification of a running workout timer (LOG-10). It only shows: the system's chronometer counts from
 * the stored start, so nothing in the app counts or writes while it is up. Its "Stop" stops the timer through
 * [WorkoutTimerStopReceiver]; a tap opens the app on today.
 */
internal object WorkoutTimerNotification {
    const val CHANNEL_ID = "workout_timer"
    const val NOTIFICATION_ID = 2

    /** The extra of the activity intent that opens the home screen on today. */
    const val EXTRA_OPEN_TODAY = "io.github.tobinstultiens.setsmith.OPEN_TODAY"

    private const val EXTRA_DATE = "workout_time_date"
    private const val EXTRA_START_MILLIS = "workout_time_start_ms"
    private const val EXTRA_START_OFFSET = "workout_time_start_offset_s"
    private const val OPEN_REQUEST = 20
    private const val STOP_REQUEST = 21

    /** Its own channel: low importance and no sound, so it is silent and does not pop up; no badge. */
    fun createChannel(context: Context) {
        NotificationManagerCompat.from(context).createNotificationChannel(
            NotificationChannelCompat
                .Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(context.getString(R.string.timer_notification_channel))
                .setDescription(context.getString(R.string.timer_notification_channel_description))
                .setShowBadge(false)
                .setSound(null, null)
                .setVibrationEnabled(false)
                .build(),
        )
    }

    /** Puts the running [time] into [intent], for the service. */
    fun putTime(
        intent: Intent,
        time: WorkoutTime,
    ): Intent =
        intent
            .putExtra(EXTRA_DATE, time.date.toString())
            .putExtra(EXTRA_START_MILLIS, time.start.instant.toEpochMilli())
            .putExtra(EXTRA_START_OFFSET, time.start.offset.totalSeconds)

    /** The running timer [putTime] put into [intent], or null if it holds none. */
    fun timeOf(intent: Intent?): WorkoutTime? {
        val date = intent?.getStringExtra(EXTRA_DATE)
        if (date == null || !intent.hasExtra(EXTRA_START_MILLIS)) return null
        val start =
            TimePoint(
                Instant.ofEpochMilli(intent.getLongExtra(EXTRA_START_MILLIS, 0)),
                ZoneOffset.ofTotalSeconds(intent.getIntExtra(EXTRA_START_OFFSET, 0)),
            )
        return runCatching { WorkoutTime(LocalDate.parse(date), start) }.getOrNull()
    }

    /** The date a stop intent is for, as [putTime] wrote it. */
    fun dateOf(intent: Intent?): LocalDate? =
        intent?.getStringExtra(EXTRA_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun build(
        context: Context,
        time: WorkoutTime,
    ): Notification {
        val locale = context.resources.configuration.locales[0]
        val started = time.start.localDateTime
        val text =
            context.getString(
                R.string.timer_notification_text,
                started.format(timeOfDayFormatter(locale, DateFormat.is24HourFormat(context))),
                time.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)),
            )
        return NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle(context.getString(R.string.timer_notification_title))
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setWhen(time.start.instant.toEpochMilli())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openToday(context))
            .addAction(0, context.getString(R.string.timer_notification_stop), stop(context, time))
            .build()
    }

    private fun openToday(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            OPEN_REQUEST,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_TODAY, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun stop(
        context: Context,
        time: WorkoutTime,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            STOP_REQUEST,
            putTime(Intent(context, WorkoutTimerStopReceiver::class.java), time),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
