package io.github.tobinstultiens.setsmith.core.domain.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.time.Clock
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton

/** The process-wide scope the update runs in, so a download goes on while the user moves between screens. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class UpdateScope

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

/** Runs one step at a time in [scope]; a step asked for while another runs is dropped. */
internal class SingleStep(
    private val scope: CoroutineScope,
) {
    private val running = Mutex()

    fun launch(step: suspend () -> Unit) {
        scope.launch {
            if (!running.tryLock()) return@launch
            try {
                step()
            } finally {
                running.unlock()
            }
        }
    }
}

/**
 * The in-app update (UPD-01): checks this repository's latest release, downloads and verifies it, and installs it
 * when the user taps Install. One per process; its [state] survives rotation and every screen sees the same one.
 *
 * - [onAppStart], once per process (later calls do nothing): removes what an earlier run left (an unfinished
 *   download, a release that is installed now), offers a verified download that is still there (verified again, so
 *   "Later" hides the notice only until the next start), and otherwise checks when [UpdateRules.isCheckDue] says so.
 * - A newer release is downloaded at once on an unmetered connection; on a metered one it stays
 *   [UpdateStatus.Available] until [download].
 * - Only one step runs at a time: a request while one runs is ignored ([SingleStep]).
 * - A file that fails verification, or that the system rejects, is deleted.
 * - In a build without updates ([UpdateEnvironment.updatesEnabled] false) nothing ever runs.
 */
@Singleton
class UpdateManager
    @Inject
    constructor(
        private val environment: UpdateEnvironment,
        private val source: ReleaseSource,
        private val downloads: UpdateDownloads,
        private val verifier: UpdateVerifier,
        private val installer: UpdateInstaller,
        private val preferences: UpdatePreferences,
        private val network: NetworkMonitor,
        private val clock: Clock,
        @param:UpdateScope private val scope: CoroutineScope,
    ) {
        private val machine =
            UpdateMachine(UpdateState(if (environment.updatesEnabled) UpdateStatus.Idle else UpdateStatus.Unavailable))
        private val steps = SingleStep(scope)
        private val started = AtomicBoolean(false)

        /** The verified download behind [UpdateStatus.Ready]; only changed by a step. */
        @Volatile
        private var verified: StoredUpdate? = null

        val state: StateFlow<UpdateState> = machine.state

        /** The start of the process: clean up, offer what is ready, check when due. Off the caller's thread. */
        fun onAppStart() {
            if (!environment.updatesEnabled || !started.compareAndSet(false, true)) return
            scope.launch { installer.outcomes.collect(::onInstallOutcome) }
            steps.launch {
                val installed = environment.installedVersionCode
                downloads.cleanUp(installed)
                downloads.stored(installed)?.let { verify(it) }
                val autoCheck = preferences.autoCheck.first()
                val due = UpdateRules.isCheckDue(autoCheck, preferences.lastCheck.first(), clock.instant())
                if (machine.status !is UpdateStatus.Ready && due) check(manual = false)
            }
        }

        /** "Check now": ignores the 24 hours and the switch, and its failures are shown. */
        fun checkNow() {
            if (environment.updatesEnabled) steps.launch { check(manual = true) }
        }

        /** "Download" of an update found on a metered connection. */
        fun download() {
            steps.launch { (machine.status as? UpdateStatus.Available)?.let { downloadAndVerify(it.update) } }
        }

        /** "Install": hands the verified update to the system installer, or asks for the permission first. */
        fun install() {
            steps.launch install@{
                val stored = verified?.takeIf { machine.status is UpdateStatus.Ready } ?: return@install
                if (!installer.canInstall()) {
                    machine.send(UpdateEvent.InstallPermissionNeeded)
                } else if (machine.send(UpdateEvent.InstallStarted)) {
                    installer.install(stored)?.let { onInstallOutcome(it) }
                }
            }
        }

        /** "Later" on the Home notice. */
        fun later() {
            machine.send(UpdateEvent.Later)
        }

        private suspend fun check(manual: Boolean) {
            if (!machine.send(UpdateEvent.CheckStarted)) return
            verified = null
            val result = source.latestRelease()
            preferences.setLastCheck(clock.instant())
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

        private suspend fun onInstallOutcome(outcome: InstallOutcome) {
            val installing = machine.status as? UpdateStatus.Installing ?: return
            if (outcome in REJECTED) {
                verified = null
                downloads.delete(installing.update.version)
            }
            machine.send(UpdateEvent.InstallFinished(outcome))
        }

        private companion object {
            /** Outcomes after which the file can never install: it is deleted. */
            val REJECTED = setOf(InstallOutcome.CONFLICT, InstallOutcome.INCOMPATIBLE, InstallOutcome.INVALID)
        }
    }
