package io.github.tobinstultiens.setsmith.feature.log.timer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.shared.NotificationPermissionPrompt
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * Asks for the notification permission once (LOG-10): after the user was asked, refused or not, an empty marker file
 * in the app's no-backup directory says so, so a later start does not ask again and a restore on another device does
 * not carry the answer over. Granting it later in the system settings works at once.
 */
class TimerNotificationPermission
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : NotificationPermissionPrompt {
        private val marker get() = File(context.noBackupFilesDir, MARKER)

        override fun shouldAsk(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED &&
                !marker.exists()

        override fun markAsked() {
            try {
                marker.createNewFile()
            } catch (_: IOException) {
                // Not remembered: the user may be asked once more on the next start, nothing worse.
            }
        }

        private companion object {
            const val MARKER = "timer_notification_asked"
        }
    }

@Module
@InstallIn(SingletonComponent::class)
internal abstract class WorkoutTimerModule {
    @Binds
    abstract fun bindNotificationPermissionPrompt(permission: TimerNotificationPermission): NotificationPermissionPrompt
}
