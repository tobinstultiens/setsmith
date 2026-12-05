package io.github.tobinstultiens.setsmith.core.domain.update

import kotlinx.coroutines.flow.Flow
import java.time.Instant

// What the update needs from outside the domain (UPD-01), implemented in `:core:data`. All functions are main-safe
// and cancellable. This is the app's only network use: nothing else may reach the network.

/** A result of a network step: a value, or why there is none. */
sealed interface Fetched<out T> {
    data class Success<T>(
        val value: T,
    ) : Fetched<T>

    data class Failure(
        val reason: UpdateFailure,
    ) : Fetched<Nothing>
}

/** The build the app runs as. */
interface UpdateEnvironment {
    /** False when this build cannot update itself (a debug build without a test endpoint): nothing is checked. */
    val updatesEnabled: Boolean

    /** The installed version name, for display. */
    val installedVersionName: String

    /** The installed version code, which a release must exceed. */
    val installedVersionCode: Long
}

/** Where the latest release comes from: this repository's GitHub releases. */
fun interface ReleaseSource {
    suspend fun latestRelease(): Fetched<ReleaseInfo>
}

/** The downloaded update in the app's private cache. */
interface UpdateDownloads {
    /**
     * Removes what an earlier run left: unfinished downloads, and every downloaded release that is not newer than
     * [installedVersionCode] or is not [keep] (when given).
     */
    suspend fun cleanUp(
        installedVersionCode: Long,
        keep: AppVersion? = null,
    )

    /** The completely downloaded update newer than [installedVersionCode], if there is one. */
    suspend fun stored(installedVersionCode: Long): StoredUpdate?

    /**
     * Downloads [update]'s checksum file and APK, reporting the bytes of the APK so far to [onProgress]. The APK is
     * written under a temporary name and gets its final name only when it is complete.
     */
    suspend fun download(
        update: AvailableUpdate,
        onProgress: (downloadedBytes: Long) -> Unit,
    ): Fetched<StoredUpdate>

    /** Deletes the downloaded files of [version]. */
    suspend fun delete(version: AppVersion)
}

/** Checks a downloaded update before it is offered (see [UpdateVerification]); null when it passes. */
fun interface UpdateVerifier {
    suspend fun verify(stored: StoredUpdate): VerificationFailure?
}

/** A session this app committed to the system installer, as the system reports it now. */
data class InstallSession(
    val id: Int,
    /** 0 to 1; a session that waits for the user's confirmation does not move. */
    val progress: Float,
)

/**
 * The end of an install session as the system reports it. [sessionId] is the session it belongs to; null when the
 * system did not say (then it counts for the install that waits, as before).
 */
data class InstallResult(
    val outcome: InstallOutcome,
    val sessionId: Int? = null,
)

/** The system's package installer. */
interface UpdateInstaller {
    /** Whether the user allowed this app to install apps; without it the system setting must be opened first. */
    fun canInstall(): Boolean

    /**
     * Hands [stored] to the system installer. Returns null once the session is committed (the outcome arrives on
     * [outcomes]), or the outcome at once when the session could not be started.
     */
    suspend fun install(stored: StoredUpdate): InstallOutcome?

    /** The result of each committed session. */
    val outcomes: Flow<InstallResult>

    /**
     * The id of the session the install attempt in progress has committed, also after the system has finished it.
     * Null when no attempt has committed one: before the first install, from the start of each new [install] until
     * its own commit, and after that session was abandoned. Only a result of this session counts for the attempt.
     */
    fun committedSessionId(): Int?

    /** The session this process committed last, while the system still has it; null when it is gone or none was. */
    suspend fun committedSession(): InstallSession?

    /** Gives up [session], which has stopped; it never installs. */
    suspend fun abandon(session: InstallSession)
}

/** The kind of connection the device has now. */
fun interface NetworkMonitor {
    /** True on a connection that is not metered (Wi-Fi, Ethernet); false when metered or offline. */
    fun isUnmetered(): Boolean
}

/** The stored options of the update, kept with the other settings. */
interface UpdatePreferences {
    /** Whether the app checks on start; true until stored. */
    val autoCheck: Flow<Boolean>

    suspend fun setAutoCheck(enabled: Boolean)

    /** When the last check was attempted, successful or not; null until the first. */
    val lastCheck: Flow<Instant?>

    suspend fun setLastCheck(time: Instant)
}
