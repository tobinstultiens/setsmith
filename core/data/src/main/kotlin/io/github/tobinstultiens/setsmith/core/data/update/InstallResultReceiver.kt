package io.github.tobinstultiens.setsmith.core.data.update

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.domain.update.InstallOutcome

/** The session a status broadcast belongs to ([PackageInstaller.EXTRA_SESSION_ID]); null when it does not say. */
internal fun sessionIdOf(intent: Intent): Int? =
    if (intent.hasExtra(PackageInstaller.EXTRA_SESSION_ID)) {
        intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, 0)
    } else {
        null
    }

/** How the receiver reaches the process's [InstallResults]. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface InstallResultsEntryPoint {
    fun installResults(): InstallResults
}

/**
 * Receives the status of an update's install session (UPD-01). Not exported: only the explicit pending intent of
 * [PackageInstallerUpdateInstaller] reaches it. When the system asks for the user's confirmation it opens the
 * system's own confirmation screen (the app is in the foreground, the user has just tapped Install); every other
 * status is handed to the installer.
 */
internal class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val results =
            EntryPointAccessors
                .fromApplication(context.applicationContext, InstallResultsEntryPoint::class.java)
                .installResults()
        val pending = status == PackageInstaller.STATUS_PENDING_USER_ACTION
        val outcome = if (pending) askUser(context, intent) else installOutcomeOf(status)
        outcome?.let { results.report(it, sessionIdOf(intent)) }
    }

    /** Opens the system's confirmation screen; null when it opened (the result comes with the next broadcast). */
    private fun askUser(
        context: Context,
        intent: Intent,
    ): InstallOutcome? {
        val confirmation =
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                ?: return InstallOutcome.FAILED
        return try {
            context.startActivity(confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            null
        } catch (_: ActivityNotFoundException) {
            InstallOutcome.FAILED
        }
    }

    companion object {
        const val ACTION = "io.github.tobinstultiens.setsmith.action.UPDATE_INSTALL_RESULT"
    }
}
