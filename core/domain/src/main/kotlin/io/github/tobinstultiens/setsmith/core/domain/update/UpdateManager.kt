package io.github.tobinstultiens.setsmith.core.domain.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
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
 * - Only one step runs at a time: a request while one runs is ignored ([SingleStep]).
 * - A file that fails verification, or that the system rejects, is deleted.
 * - An install result counts only for the session the last install committed ([UpdateSteps.onInstallResult]).
 * - A step that ends with an unexpected error never crashes the app: it ends as [UpdateEvent.StepFailed] (silent for
 *   the automatic check at start). Cancellation is not caught.
 * - An install that sends no result (the system's confirmation was never shown, or was left) does not stay
 *   [UpdateStatus.Installing]: [onForeground] and [checkNow] start an [InstallWatch], which makes it ready again
 *   when its session is gone or stopped moving. The watch waits outside the step turn, so Install and Check now work
 *   as soon as a result settles the install.
 * - In a build without updates ([UpdateEnvironment.updatesEnabled] false) nothing ever runs.
 */
@Singleton
class UpdateManager
    @Inject
    constructor(
        private val environment: UpdateEnvironment,
        source: ReleaseSource,
        downloads: UpdateDownloads,
        verifier: UpdateVerifier,
        private val installer: UpdateInstaller,
        preferences: UpdatePreferences,
        network: NetworkMonitor,
        clock: Clock,
        @param:UpdateScope private val scope: CoroutineScope,
    ) {
        private val steps =
            UpdateSteps(source, downloads, verifier, installer, UpdateContext(environment, preferences, network, clock))
        private val machine = steps.machine
        private val runner = SingleStep(scope)
        private val watch = InstallWatch(machine, installer, runner, scope)
        private val started = AtomicBoolean(false)

        val state: StateFlow<UpdateState> = machine.state

        /** The start of the process: clean up, offer what is ready, check when due. Off the caller's thread. */
        fun onAppStart() {
            if (!environment.updatesEnabled || !started.compareAndSet(false, true)) return
            scope.launch { installer.outcomes.collect { result -> attempt { steps.onInstallResult(result) } } }
            run(manual = false) { steps.startUp() }
        }

        /** The app is in front again: an install that is still waiting for a result is watched. */
        fun onForeground() {
            if (environment.updatesEnabled) watch.start()
        }

        /**
         * "Check now": ignores the 24 hours and the switch, and its failures are shown. During an install it checks
         * nothing and returns at once: it only starts the [InstallWatch], so an install that stalled becomes ready
         * again and one that moves goes on.
         */
        fun checkNow() {
            if (machine.status is UpdateStatus.Installing) {
                onForeground()
            } else {
                run { steps.check(manual = true) }
            }
        }

        /** "Download" of an update found on a metered connection. */
        fun download() {
            run { steps.downloadAvailable() }
        }

        /** "Install": hands the verified update to the system installer, or asks for the permission first. */
        fun install() {
            run { steps.install() }
        }

        /** "Later" on the Home notice. */
        fun later() {
            machine.send(UpdateEvent.Later)
        }

        private fun run(
            manual: Boolean = true,
            step: suspend () -> Unit,
        ) {
            if (environment.updatesEnabled) runner.launch(step) { steps.onFailure(manual) }
        }
    }
