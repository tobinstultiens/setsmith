package io.github.tobinstultiens.setsmith.feature.data

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.tobinstultiens.setsmith.MainActivity
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import javax.inject.Inject

/**
 * Tells the user that automatic backup (DAT-02) needs them: the folder is gone, its permission was lost, or backups
 * keep failing. One notification at a time; a later problem replaces it and a successful backup removes it.
 *
 * Without the notification permission (Android 13 and later, asked for when a folder is chosen) nothing is posted;
 * the backup screen shows the problem either way.
 */
class BackupNotifier
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val manager get() = NotificationManagerCompat.from(context)

        fun notifyProblem(outcome: AutomaticBackupOutcome) {
            val text =
                when (outcome) {
                    AutomaticBackupOutcome.FOLDER_MISSING -> R.string.backup_notification_folder_missing
                    AutomaticBackupOutcome.PERMISSION_LOST -> R.string.backup_notification_permission_lost
                    AutomaticBackupOutcome.WRITE_FAILED -> R.string.backup_notification_write_failed
                    AutomaticBackupOutcome.WRITTEN -> return
                }
            if (!mayNotify()) return
            manager.createNotificationChannel(
                NotificationChannelCompat
                    .Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName(context.getString(R.string.backup_notification_channel))
                    .build(),
            )
            val open =
                PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            val message = context.getString(text)
            val notification =
                NotificationCompat
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification_backup)
                    .setContentTitle(context.getString(R.string.backup_notification_title))
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build()
            try {
                manager.notify(NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
                // The permission was withdrawn a moment ago; the backup screen still shows the problem.
            }
        }

        fun clear() {
            manager.cancel(NOTIFICATION_ID)
        }

        private fun mayNotify(): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

        companion object {
            const val CHANNEL_ID = "automatic_backup"
            const val NOTIFICATION_ID = 35
        }
    }
