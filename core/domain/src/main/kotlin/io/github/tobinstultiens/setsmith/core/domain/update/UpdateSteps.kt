package io.github.tobinstultiens.setsmith.core.domain.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.time.Clock

/**
 * Runs [block] and returns the exception it ended with, or null. Cancellation and errors (`Error`) are not caught:
 * they are thrown again, so a cancelled step stays cancelled.
 */
internal suspend fun attempt(block: suspend () -> Unit): Exception? {
    val error = runCatching { block() }.exceptionOrNull() ?: return null
    if (error is CancellationException || error !is Exception) throw error
    return error
}

/** The state of the update; every change goes through [UpdateState.reduce]. */
internal class UpdateMachine(
    initial: UpdateState,
) {
    private val flow = MutableStateFlow(initial)

    val state: StateFlow<UpdateState> = flow.asStateFlow()

    val status: UpdateStatus get() = flow.value.status

    /** Applies [event]; returns whether the status changed. [UpdateState.reduce] is pure, so it can be asked again. */
    fun send(event: UpdateEvent): Boolean {
        val before = flow.getAndUpdate { it.reduce(event) }
        return before.status != before.reduce(event).status
    }
}

/**
 * Runs one step at a time in [scope]; a step asked for while another runs is dropped. A step that ends with an
 * exception (not a cancellation) never reaches the scope: its `onFailure` runs, still holding the turn.
 */
internal class SingleStep(
    private val scope: CoroutineScope,
) {
    private val running = Mutex()

    fun launch(
        step: suspend () -> Unit,
        onFailure: suspend () -> Unit,
    ) {
        scope.launch {
            if (!running.tryLock()) return@launch
            try {
                if (attempt(step) != null) onFailure()
            } finally {
                running.unlock()
            }
        }
    }
}

/** What the steps read about the app and the device. */
internal class UpdateContext(
    val environment: UpdateEnvironment,
    val preferences: UpdatePreferences,
    val network: NetworkMonitor,
    val clock: Clock,
)

/** The steps of the update (UPD-01), run one at a time by [UpdateManager]; see there for the behaviour. */
internal class UpdateSteps(
    private val source: ReleaseSource,
    private val downloads: UpdateDownloads,
    private val verifier: UpdateVerifier,
    private val installer: UpdateInstaller,
    context: UpdateContext,
) {
    private val environment = context.environment
    private val preferences = context.preferences
    private val network = context.network
    private val clock = context.clock

    /** The state, changed only through [UpdateState.reduce]. */
    val machine =
        UpdateMachine(UpdateState(if (environment.updatesEnabled) UpdateStatus.Idle else UpdateStatus.Unavailable))

    /** The verified download behind [UpdateStatus.Ready]; only changed by a step. */
    @Volatile
    private var verified: StoredUpdate? = null

    suspend fun startUp() {
        val installed = environment.installedVersionCode
        downloads.cleanUp(installed)
        downloads.stored(installed)?.let { verify(it) }
        val due = UpdateRules.isCheckDue(preferences.autoCheck.first(), preferences.lastCheck.first(), clock.instant())
        if (machine.status !is UpdateStatus.Ready && due) check(manual = false)
    }

    suspend fun check(manual: Boolean) {
        if (!machine.send(UpdateEvent.CheckStarted)) return
        verified = null
        val result = source.latestRelease()
        // A time that cannot be stored only means the next start checks again; it does not stop this check.
        attempt { preferences.setLastCheck(clock.instant()) }
        val installed = environment.installedVersionCode
        val decision =
            when (result) {
                is Fetched.Failure -> null.also { machine.send(UpdateEvent.CheckFailed(result.reason, manual)) }
                is Fetched.Success -> UpdateRules.evaluate(result.value, installed)
            }
        when (decision) {
            null -> {}

            ReleaseDecision.NotNewer -> {
                downloads.cleanUp(installed)
                machine.send(UpdateEvent.NoNewerRelease)
            }

            is ReleaseDecision.Unusable -> {
                val tooLarge = decision.reason == ReleaseDecision.Reason.TOO_LARGE
                val reason = if (tooLarge) UpdateFailure.TOO_LARGE else UpdateFailure.UNEXPECTED_ANSWER
                machine.send(UpdateEvent.CheckFailed(reason, manual))
            }

            is ReleaseDecision.Newer -> {
                found(decision.update)
            }
        }
    }

    /** "Download" of an update found on a metered connection. */
    suspend fun downloadAvailable() {
        (machine.status as? UpdateStatus.Available)?.let { downloadAndVerify(it.update) }
    }

    suspend fun install() {
        val stored = verified?.takeIf { machine.status is UpdateStatus.Ready } ?: return
        if (!installer.canInstall()) {
            machine.send(UpdateEvent.InstallPermissionNeeded)
        } else if (machine.send(UpdateEvent.InstallStarted)) {
            installer.install(stored)?.let { onInstallOutcome(it) }
        }
    }

    suspend fun onInstallOutcome(outcome: InstallOutcome) {
        val installing = machine.status as? UpdateStatus.Installing ?: return
        val rejected = outcome in REJECTED
        if (rejected) verified = null
        machine.send(UpdateEvent.InstallFinished(outcome))
        if (rejected) downloads.delete(installing.update.version)
    }

    /**
     * An install that no result came for: when its session is gone, or its progress has not moved within
     * [UpdateRules.INSTALL_STALL_WINDOW], the session is abandoned and the verified update is ready again. A result
     * that comes meanwhile settles it instead.
     */
    suspend fun resolveInstalling() {
        if (machine.status !is UpdateStatus.Installing) return
        val before = installer.committedSession()
        delay(UpdateRules.INSTALL_STALL_WINDOW.toMillis())
        val after = installer.committedSession()
        val stalled = after == null || before == null || after.progress == before.progress
        if (stalled && machine.status is UpdateStatus.Installing) {
            after?.let { attempt { installer.abandon(it) } }
            machine.send(UpdateEvent.InstallStalled)
        }
    }

    /** A step ended with an unexpected error: a file it was downloading or checking is deleted. */
    suspend fun onFailure(manual: Boolean) {
        val broken =
            when (val status = machine.status) {
                is UpdateStatus.Downloading -> status.update
                is UpdateStatus.Verifying -> status.update
                else -> null
            }
        if (broken != null) verified = null
        machine.send(UpdateEvent.StepFailed(manual))
        if (broken != null) attempt { downloads.delete(broken.version) }
    }

    /** A newer release: a download of it that is still there is verified again, else downloaded if unmetered. */
    private suspend fun found(update: AvailableUpdate) {
        val installed = environment.installedVersionCode
        downloads.cleanUp(installed, keep = update.version)
        machine.send(UpdateEvent.Found(update))
        val stored = downloads.stored(installed)?.takeIf { it.update.version == update.version }
        when {
            stored != null -> verify(stored.copy(update = update))
            network.isUnmetered() -> downloadAndVerify(update)
        }
    }

    private suspend fun downloadAndVerify(update: AvailableUpdate) {
        if (!machine.send(UpdateEvent.DownloadStarted(update))) return
        when (val result = downloads.download(update) { machine.send(UpdateEvent.DownloadProgressed(it)) }) {
            is Fetched.Failure -> {
                downloads.delete(update.version)
                machine.send(UpdateEvent.DownloadFailed(result.reason))
            }

            is Fetched.Success -> {
                verify(result.value)
            }
        }
    }

    private suspend fun verify(stored: StoredUpdate) {
        if (!machine.send(UpdateEvent.VerificationStarted(stored.update))) return
        val failure = verifier.verify(stored)
        if (failure != null) {
            downloads.delete(stored.update.version)
            machine.send(UpdateEvent.VerificationFailed(failure))
        } else {
            verified = stored
            machine.send(UpdateEvent.Verified)
        }
    }

    private companion object {
        /** Outcomes after which the file can never install: it is deleted. */
        val REJECTED = setOf(InstallOutcome.CONFLICT, InstallOutcome.INCOMPATIBLE, InstallOutcome.INVALID)
    }
}
