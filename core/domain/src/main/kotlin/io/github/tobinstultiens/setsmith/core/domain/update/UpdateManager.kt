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

/**
 * The in-app update (UPD-01): checks this repository's latest release, downloads and verifies it, and installs it
 * when the user taps Install. One per process; its [state] survives rotation and every screen sees the same one.
 *
 * - [onAppStart], once per process (later calls do nothing): removes what an earlier run left (an unfinished
 *   download, a release that is installed now), offers a verified download that is still there (verified again, so
 *   "Later" hides the notice only until the next start), and otherwise checks when [UpdateRules.isCheckDue] says so.
 * - A newer release is downloaded at once on an unmetered connection; on a metered one it stays
 *   [UpdateStatus.Available] until [download].
 * - Only one step runs at a time: a request while one runs is ignored. Every state change goes through
 *   [UpdateState.reduce].
 * - A file that fails verification, or that the system rejects, is deleted.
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
            MutableStateFlow(
                UpdateState(if (environment.updatesEnabled) UpdateStatus.Idle else UpdateStatus.Unavailable),
            )
        private val started = AtomicBoolean(false)
        private val work = Mutex()

        /** The verified download behind [UpdateStatus.Ready]; only changed while [work] is held. */
        @Volatile
        private var verified: StoredUpdate? = null

        val state: StateFlow<UpdateState> = machine.asStateFlow()

        /** The start of the process: clean up, offer what is ready, check when due. Off the caller's thread. */
        fun onAppStart() {
            if (!environment.updatesEnabled || !started.compareAndSet(false, true)) return
            scope.launch { installer.outcomes.collect(::onInstallOutcome) }
            exclusive { startUp() }
        }

        /** "Check now": ignores the 24 hours, and its failures are shown. */
        fun checkNow() = exclusive { check(manual = true) }

        /** "Download" of an update found on a metered connection. */
        fun download() =
            exclusive {
                (machine.value.status as? UpdateStatus.Available)?.let { downloadAndVerify(it.update) }
            }

        /** "Install": hands the verified update to the system installer, or asks for the permission first. */
        fun install() = exclusive { installReady() }

        /** "Later" on the Home notice. */
        fun later() {
            send(UpdateEvent.Later)
        }

        suspend fun setAutoCheck(enabled: Boolean) = preferences.setAutoCheck(enabled)

        private fun exclusive(block: suspend () -> Unit) {
            if (!environment.updatesEnabled) return
            scope.launch {
                if (!work.tryLock()) return@launch
                try {
                    block()
                } finally {
                    work.unlock()
                }
            }
        }

        /** Applies [event]; returns whether the status changed. [UpdateState.reduce] is pure, so it can be asked again. */
        private fun send(event: UpdateEvent): Boolean {
            val before = machine.getAndUpdate { it.reduce(event) }
            return before.status != before.reduce(event).status
        }

        private suspend fun startUp() {
            val installed = environment.installedVersionCode
            downloads.cleanUp(installed)
            downloads.stored(installed)?.let { stored ->
                verify(stored)
                if (machine.value.status is UpdateStatus.Ready) return
            }
            if (UpdateRules.isCheckDue(preferences.autoCheck.first(), preferences.lastCheck.first(), clock.instant())) {
                check(manual = false)
            }
        }

        private suspend fun check(manual: Boolean) {
            if (!send(UpdateEvent.CheckStarted)) return
            verified = null
            val result = source.latestRelease()
            preferences.setLastCheck(clock.instant())
            val release =
                when (result) {
                    is Fetched.Failure -> {
                        send(UpdateEvent.CheckFailed(result.reason, manual))
                        return
                    }

                    is Fetched.Success -> result.value
                }
            val installed = environment.installedVersionCode
            when (val decision = UpdateRules.evaluate(release, installed)) {
                ReleaseDecision.NotNewer -> {
                    downloads.cleanUp(installed)
                    send(UpdateEvent.NoNewerRelease)
                }

                is ReleaseDecision.Unusable -> {
                    val reason =
                        if (decision.reason == ReleaseDecision.Reason.TOO_LARGE) {
                            UpdateFailure.TOO_LARGE
                        } else {
                            UpdateFailure.UNEXPECTED_ANSWER
                        }
                    send(UpdateEvent.CheckFailed(reason, manual))
                }

                is ReleaseDecision.Newer -> found(decision.update)
            }
        }

        /** A newer release: a download of it that is still there is verified again, else downloaded if unmetered. */
        private suspend fun found(update: AvailableUpdate) {
            val installed = environment.installedVersionCode
            downloads.cleanUp(installed, keep = update.version)
            send(UpdateEvent.Found(update))
            val stored = downloads.stored(installed)?.takeIf { it.update.version == update.version }
            when {
                stored != null -> verify(stored.copy(update = update))
                network.isUnmetered() -> downloadAndVerify(update)
            }
        }

        private suspend fun downloadAndVerify(update: AvailableUpdate) {
            if (!send(UpdateEvent.DownloadStarted(update))) return
            when (val result = downloads.download(update) { send(UpdateEvent.DownloadProgressed(it)) }) {
                is Fetched.Failure -> {
                    downloads.delete(update.version)
                    send(UpdateEvent.DownloadFailed(result.reason))
                }

                is Fetched.Success -> verify(result.value)
            }
        }

        private suspend fun verify(stored: StoredUpdate) {
            if (!send(UpdateEvent.VerificationStarted(stored.update))) return
            val failure = verifier.verify(stored)
            if (failure != null) {
                downloads.delete(stored.update.version)
                send(UpdateEvent.VerificationFailed(failure))
            } else {
                verified = stored
                send(UpdateEvent.Verified)
            }
        }

        private suspend fun installReady() {
            if (machine.value.status !is UpdateStatus.Ready) return
            val stored = verified ?: return
            if (!installer.canInstall()) {
                send(UpdateEvent.InstallPermissionNeeded)
                return
            }
            if (!send(UpdateEvent.InstallStarted)) return
            installer.install(stored)?.let { onInstallOutcome(it) }
        }

        private suspend fun onInstallOutcome(outcome: InstallOutcome) {
            val installing = machine.value.status as? UpdateStatus.Installing ?: return
            if (outcome in REJECTED) {
                verified = null
                downloads.delete(installing.update.version)
            }
            send(UpdateEvent.InstallFinished(outcome))
        }

        private companion object {
            /** Outcomes after which the file can never install: it is deleted. */
            val REJECTED = setOf(InstallOutcome.CONFLICT, InstallOutcome.INCOMPATIBLE, InstallOutcome.INVALID)
        }
    }
