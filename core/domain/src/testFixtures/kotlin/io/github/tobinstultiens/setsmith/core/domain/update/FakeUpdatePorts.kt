package io.github.tobinstultiens.setsmith.core.domain.update

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant

/** Fakes of the update's ports (UPD-01), for the domain's and the screens' tests. */
class FakeUpdateEnvironment(
    override var updatesEnabled: Boolean = true,
    override var installedVersionName: String = "1.0.0",
    override var installedVersionCode: Long = AppVersion(1, 0, 0).versionCode,
) : UpdateEnvironment

/**
 * Answers with [answer], or throws [error]; [calls] counts the requests. [gate], when set, holds the answer until it
 * completes.
 */
class FakeReleaseSource(
    var answer: Fetched<ReleaseInfo> = Fetched.Failure(UpdateFailure.OFFLINE),
) : ReleaseSource {
    var calls = 0
    var gate: CompletableDeferred<Unit>? = null
    var error: Exception? = null

    override suspend fun latestRelease(): Fetched<ReleaseInfo> {
        calls++
        gate?.await()
        error?.let { throw it }
        return answer
    }
}

/** Keeps "downloaded" updates in memory; [result] decides what a download returns, [error] is thrown by it. */
class FakeUpdateDownloads : UpdateDownloads {
    val files = mutableMapOf<AppVersion, StoredUpdate>()
    var result: ((AvailableUpdate) -> Fetched<StoredUpdate>)? = null
    var downloads = 0
    var cleanUps = 0
    var progress: List<Long> = listOf()
    val deleted = mutableListOf<AppVersion>()
    var error: Exception? = null

    override suspend fun cleanUp(
        installedVersionCode: Long,
        keep: AppVersion?,
    ) {
        cleanUps++
        files.keys.removeAll { it.versionCode <= installedVersionCode || (keep != null && it != keep) }
    }

    override suspend fun stored(installedVersionCode: Long): StoredUpdate? =
        files.values.filter { it.update.version.versionCode > installedVersionCode }.maxByOrNull { it.update.version }

    override suspend fun download(
        update: AvailableUpdate,
        onProgress: (downloadedBytes: Long) -> Unit,
    ): Fetched<StoredUpdate> {
        downloads++
        progress.forEach(onProgress)
        error?.let { throw it }
        val outcome = result?.invoke(update) ?: Fetched.Success(StoredUpdate(update, "ab".repeat(32)))
        if (outcome is Fetched.Success) files[update.version] = outcome.value
        return outcome
    }

    override suspend fun delete(version: AppVersion) {
        deleted += version
        files.remove(version)
    }
}

/** Answers [failure], or throws [error]. */
class FakeUpdateVerifier(
    var failure: VerificationFailure? = null,
) : UpdateVerifier {
    val verified = mutableListOf<StoredUpdate>()
    var error: Exception? = null

    override suspend fun verify(stored: StoredUpdate): VerificationFailure? {
        verified += stored
        error?.let { throw it }
        return failure
    }
}

/**
 * [immediate] is what [install] returns; [error] is thrown by it. Like the real installer, an install forgets the
 * committed session at its start, and one that commits gets the next session id (1, 2, ...), which
 * [committedSessionId] answers until a new install starts or the session is abandoned. [sessions] are what
 * [committedSession] answers, one per call (the last one repeats); [abandoned] records what was given up.
 */
class FakeUpdateInstaller(
    var allowed: Boolean = true,
    var immediate: InstallOutcome? = null,
) : UpdateInstaller {
    val installed = mutableListOf<StoredUpdate>()
    var error: Exception? = null
    var sessions: List<InstallSession?> = listOf()
    var sessionQueries = 0
    val abandoned = mutableListOf<InstallSession>()
    private var committedId: Int? = null
    private var commits = 0
    private val results = MutableSharedFlow<InstallResult>(extraBufferCapacity = 8)

    override fun canInstall(): Boolean = allowed

    /** When set, [install] holds the step turn until it completes, as while it writes the file into its session. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun install(stored: StoredUpdate): InstallOutcome? {
        committedId = null
        installed += stored
        gate?.await()
        error?.let { throw it }
        if (immediate == null) committedId = ++commits
        return immediate
    }

    override val outcomes: Flow<InstallResult> = results

    override fun committedSessionId(): Int? = committedId

    override suspend fun committedSession(): InstallSession? =
        sessions.getOrNull(sessionQueries++.coerceAtMost(sessions.lastIndex.coerceAtLeast(0)))

    override suspend fun abandon(session: InstallSession) {
        if (committedId == session.id) committedId = null
        abandoned += session
    }

    /** The system reports the end of a committed session, of session [sessionId] when given. */
    fun report(
        outcome: InstallOutcome,
        sessionId: Int? = null,
    ) {
        check(results.tryEmit(InstallResult(outcome, sessionId)))
    }
}

class FakeNetworkMonitor(
    var unmetered: Boolean = true,
) : NetworkMonitor {
    override fun isUnmetered(): Boolean = unmetered
}

/** Kept in memory; [writeError] is thrown when the time of the last check is stored. */
class FakeUpdatePreferences(
    autoCheck: Boolean = true,
    lastCheck: Instant? = null,
) : UpdatePreferences {
    override val autoCheck = MutableStateFlow(autoCheck)
    override val lastCheck = MutableStateFlow(lastCheck)
    var writeError: Exception? = null

    override suspend fun setAutoCheck(enabled: Boolean) {
        autoCheck.value = enabled
    }

    override suspend fun setLastCheck(time: Instant) {
        writeError?.let { throw it }
        lastCheck.value = time
    }
}

/** Builds releases and updates for tests. */
object UpdateFixtures {
    fun release(
        tag: String = "v1.1.0",
        draft: Boolean = false,
        prerelease: Boolean = false,
        notes: String = "## What's Changed\n* Faster start",
        apkSize: Long = 8_000_000,
        assets: List<ReleaseAsset>? = null,
    ): ReleaseInfo {
        val name = tag.removePrefix("v")
        return ReleaseInfo(
            tagName = tag,
            draft = draft,
            prerelease = prerelease,
            notes = notes,
            assets =
                assets ?: listOf(
                    ReleaseAsset("setsmith-$name.apk", apkSize, "https://github.com/x/setsmith-$name.apk"),
                    ReleaseAsset("setsmith-$name.apk.sha256", 85, "https://github.com/x/setsmith-$name.apk.sha256"),
                    ReleaseAsset("setsmith-$name-mapping.txt", 80_000_000, "https://github.com/x/mapping.txt"),
                ),
        )
    }

    fun update(version: AppVersion = AppVersion(1, 1, 0)): AvailableUpdate =
        (UpdateRules.evaluate(release("v$version"), 0) as ReleaseDecision.Newer).update
}
