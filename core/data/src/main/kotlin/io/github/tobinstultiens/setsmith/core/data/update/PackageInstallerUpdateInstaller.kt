package io.github.tobinstultiens.setsmith.core.data.update

import android.content.Context
import android.content.pm.PackageInstaller
import io.github.tobinstultiens.setsmith.core.domain.update.InstallOutcome
import io.github.tobinstultiens.setsmith.core.domain.update.InstallResult
import io.github.tobinstultiens.setsmith.core.domain.update.InstallSession
import io.github.tobinstultiens.setsmith.core.domain.update.StoredUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateInstaller
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Where [InstallResultReceiver] hands the outcome of a session to the installer. One per process. */
internal class InstallResults {
    private val results = MutableSharedFlow<InstallResult>(extraBufferCapacity = 8)

    val flow: Flow<InstallResult> = results.asSharedFlow()

    /** The [outcome] of session [sessionId]; null when the system did not say which session it was. */
    fun report(
        outcome: InstallOutcome,
        sessionId: Int?,
    ) {
        results.tryEmit(InstallResult(outcome, sessionId))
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
 * Installs a verified update with the system's package installer session API (UPD-01), through [sessions]
 * ([PackageInstallerSessions]).
 *
 * The APK is copied from the private cache into a session for this app's own package name; its SHA-256 is computed
 * again while it is copied and the session is abandoned unless it is still the verified one, so the file cannot be
 * swapped between the check and the install. The commit's result goes to [InstallResultReceiver], which is not
 * exported and is reached only through the explicit pending intent of the session. A session that is not committed,
 * for whatever reason (a documented failure, an unexpected exception, cancellation), is abandoned; an unexpected
 * exception then goes on to the caller.
 *
 * On Android 12 (API 31) and later the session asks for `USER_ACTION_NOT_REQUIRED`; the system honours it only for
 * an app that updates itself, targets a recent enough API level and holds `UPDATE_PACKAGES_WITHOUT_USER_ACTION`;
 * otherwise the system's confirmation is shown, which the receiver opens. The system itself still refuses an APK that
 * is not signed like the installed app.
 */
internal class PackageInstallerUpdateInstaller(
    private val context: Context,
    private val files: UpdateFiles,
    private val results: InstallResults,
    private val sessions: InstallSessions,
    private val ioDispatcher: CoroutineDispatcher,
) : UpdateInstaller {
    /**
     * The committed session of the install attempt in progress. Cleared when a new attempt starts and when the
     * session is abandoned, so no earlier session's result can count for a later attempt.
     */
    @Volatile
    private var committed: Int? = null

    override fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    override val outcomes: Flow<InstallResult> = results.flow

    override fun committedSessionId(): Int? = committed

    override suspend fun install(stored: StoredUpdate): InstallOutcome? {
        // A new attempt: until its own session is committed, no session's result belongs to it.
        committed = null
        return withContext(ioDispatcher) {
            val apk = files.apk(stored.update.version)
            if (!apk.isFile) return@withContext InstallOutcome.INVALID
            val id =
                try {
                    sessions.create(apk.length())
                } catch (_: IOException) {
                    return@withContext InstallOutcome.STORAGE
                } catch (_: SecurityException) {
                    return@withContext InstallOutcome.BLOCKED
                }
            var handedOver = false
            try {
                writeAndCommit(id, apk, stored.expectedSha256).also { handedOver = it == null }
            } finally {
                if (!handedOver) abandonSession(id)
            }
        }
    }

    /** Null once session [id] is committed; the outcome when it cannot be. */
    private fun writeAndCommit(
        id: Int,
        apk: File,
        expectedSha256: String,
    ): InstallOutcome? =
        try {
            if (sessions.write(id, apk) == expectedSha256) {
                // Before the commit, so its result (which may come at once) is known to be this session's.
                committed = id
                sessions.commit(id)
                null
            } else {
                InstallOutcome.INVALID
            }
        } catch (_: IOException) {
            InstallOutcome.STORAGE
        } catch (_: SecurityException) {
            InstallOutcome.BLOCKED
        }

    override suspend fun committedSession(): InstallSession? =
        withContext(ioDispatcher) {
            committed?.let { id -> sessions.progress(id)?.let { InstallSession(id, it) } }
        }

    override suspend fun abandon(session: InstallSession) {
        withContext(ioDispatcher) { abandonSession(session.id) }
    }

    /** Gives up session [id]; when it is the attempt's committed one, the attempt no longer has one. */
    private fun abandonSession(id: Int) {
        if (committed == id) committed = null
        sessions.abandon(id)
    }
}
