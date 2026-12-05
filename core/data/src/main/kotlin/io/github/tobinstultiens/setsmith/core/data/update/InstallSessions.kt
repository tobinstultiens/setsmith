package io.github.tobinstultiens.setsmith.core.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * The system's install sessions as [PackageInstallerUpdateInstaller] uses them: [PackageInstallerSessions] in the
 * app, a fake in tests. [create], [write] and [commit] throw [IOException] or [SecurityException] for the failures
 * Android documents, and may throw anything else.
 */
internal interface InstallSessions {
    /** A new session for an APK of [size] bytes; its id. */
    fun create(size: Long): Int

    /** Opens session [id], copies [apk] into it and closes it again; the SHA-256 of what was copied. */
    fun write(
        id: Int,
        apk: File,
    ): String

    /** Commits session [id]; its result comes to [InstallResultReceiver]. */
    fun commit(id: Int)

    /** Gives up session [id]; nothing happens when it is gone. */
    fun abandon(id: Int)

    /** The progress of session [id], 0 to 1; null when the system no longer has it. */
    fun progress(id: Int): Float?
}

/** [InstallSessions] on Android's [PackageInstaller]. */
internal class PackageInstallerSessions(
    private val context: Context,
) : InstallSessions {
    private val installer: PackageInstaller get() = context.packageManager.packageInstaller

    override fun create(size: Long): Int = installer.createSession(params(size))

    override fun write(
        id: Int,
        apk: File,
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        installer.openSession(id).use { session ->
            session.openWrite(SESSION_FILE, 0, apk.length()).use { out ->
                apk.inputStream().use { input ->
                    input.forEachChunk { buffer, n ->
                        digest.update(buffer, 0, n)
                        out.write(buffer, 0, n)
                    }
                }
                session.fsync(out)
            }
        }
        return digest.digest().toHex()
    }

    override fun commit(id: Int) {
        installer.openSession(id).use { it.commit(resultSender(id)) }
    }

    override fun abandon(id: Int) {
        try {
            installer.abandonSession(id)
        } catch (_: SecurityException) {
            // The session is gone (installed, or given up by the system): nothing is left to give up.
        }
    }

    override fun progress(id: Int): Float? = installer.getSessionInfo(id)?.progress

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
