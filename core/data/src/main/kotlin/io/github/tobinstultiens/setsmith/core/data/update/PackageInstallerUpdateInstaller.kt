package io.github.tobinstultiens.setsmith.core.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import io.github.tobinstultiens.setsmith.core.domain.update.InstallOutcome
import io.github.tobinstultiens.setsmith.core.domain.update.StoredUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateInstaller
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.MessageDigest

/** Where [InstallResultReceiver] hands the outcome of a session to the installer. One per process. */
internal class InstallResults {
    private val outcomes = MutableSharedFlow<InstallOutcome>(extraBufferCapacity = 8)

    val flow: Flow<InstallOutcome> = outcomes.asSharedFlow()

    fun report(outcome: InstallOutcome) {
        outcomes.tryEmit(outcome)
    }
}

/** The outcome a `PackageInstaller.STATUS_*` stands for; [PackageInstaller.STATUS_PENDING_USER_ACTION] is none. */
internal fun installOutcomeOf(status: Int): InstallOutcome =
    when (status) {
        PackageInstaller.STATUS_SUCCESS -> InstallOutcome.SUCCESS
        PackageInstaller.STATUS_FAILURE_ABORTED -> InstallOutcome.CANCELLED
        PackageInstaller.STATUS_FAILURE_BLOCKED -> InstallOutcome.BLOCKED
        PackageInstaller.STATUS_FAILURE_CONFLICT -> InstallOutcome.CONFLICT
        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> InstallOutcome.INCOMPATIBLE
        PackageInstaller.STATUS_FAILURE_INVALID -> InstallOutcome.INVALID
        PackageInstaller.STATUS_FAILURE_STORAGE -> InstallOutcome.STORAGE
        // STATUS_FAILURE, STATUS_FAILURE_TIMEOUT (Android 14) and anything newer.
        else -> InstallOutcome.FAILED
    }

/**
 * Installs a verified update with the system's package installer session API (UPD-01).
 *
 * The APK is copied from the private cache into a session for this app's own package name; its SHA-256 is computed
 * again while it is copied and the session is abandoned unless it is still the verified one, so the file cannot be
 * swapped between the check and the install. The commit's result goes to [InstallResultReceiver], which is not
 * exported and is reached only through the explicit pending intent made here.
 *
 * On Android 12 (API 31) and later the session asks for [PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED];
 * the system honours it only for an app that updates itself, targets a recent enough API level and holds
 * `UPDATE_PACKAGES_WITHOUT_USER_ACTION`; otherwise the system's confirmation is shown, which the receiver opens.
 * The system itself still refuses an APK that is not signed like the installed app.
 */
internal class PackageInstallerUpdateInstaller(
    private val context: Context,
    private val files: UpdateFiles,
    private val results: InstallResults,
    private val ioDispatcher: CoroutineDispatcher,
) : UpdateInstaller {
    override fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    override val outcomes: Flow<InstallOutcome> = results.flow

    override suspend fun install(stored: StoredUpdate): InstallOutcome? =
        withContext(ioDispatcher) {
            val apk = files.apk(stored.update.version)
            if (!apk.isFile) return@withContext InstallOutcome.INVALID
            val installer = context.packageManager.packageInstaller
            val sessionId =
                try {
                    installer.createSession(params(apk.length()))
                } catch (_: IOException) {
                    return@withContext InstallOutcome.STORAGE
                } catch (_: SecurityException) {
                    return@withContext InstallOutcome.BLOCKED
                }
            installer.openSession(sessionId).use { session ->
                try {
                    val sha = write(session, apk)
                    if (sha != stored.expectedSha256) {
                        session.abandon()
                        return@withContext InstallOutcome.INVALID
                    }
                    session.commit(resultSender(sessionId))
                    null
                } catch (_: IOException) {
                    session.abandon()
                    InstallOutcome.STORAGE
                } catch (_: SecurityException) {
                    session.abandon()
                    InstallOutcome.BLOCKED
                }
            }
        }

    private fun params(size: Long) =
        PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(size)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
            }
        }

    /** Copies [apk] into the session and returns the SHA-256 of what was copied. */
    private fun write(
        session: PackageInstaller.Session,
        apk: java.io.File,
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        session.openWrite(SESSION_FILE, 0, apk.length()).use { out ->
            apk.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                    out.write(buffer, 0, n)
                }
            }
            session.fsync(out)
        }
        return digest.digest().toHex()
    }

    /**
     * The explicit, mutable pending intent the system fills with the session's status. Mutable because the system
     * adds the extras; explicit (this app's own, not exported receiver), so no other app can receive or redirect it.
     */
    private fun resultSender(sessionId: Int) =
        PendingIntent
            .getBroadcast(
                context,
                sessionId,
                Intent(context, InstallResultReceiver::class.java).setAction(InstallResultReceiver.ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0,
            ).intentSender

    private companion object {
        const val SESSION_FILE = "setsmith.apk"
    }
}
