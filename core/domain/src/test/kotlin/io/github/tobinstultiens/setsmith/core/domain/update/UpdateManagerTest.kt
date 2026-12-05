package io.github.tobinstultiens.setsmith.core.domain.update

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateManagerTest {
    private val now = Instant.parse("2026-12-05T10:00:00Z")
    private val environment = FakeUpdateEnvironment()
    private val source = FakeReleaseSource(Fetched.Success(UpdateFixtures.release("v1.1.0")))
    private val downloads = FakeUpdateDownloads()
    private val verifier = FakeUpdateVerifier()
    private val installer = FakeUpdateInstaller()
    private val preferences = FakeUpdatePreferences()
    private val network = FakeNetworkMonitor()
    private val update = UpdateFixtures.update(AppVersion(1, 1, 0))

    private fun manager(scope: CoroutineScope) =
        UpdateManager(
            environment,
            source,
            downloads,
            verifier,
            installer,
            preferences,
            network,
            Clock.fixed(now, ZoneOffset.UTC),
            scope,
        )

    /**
     * The manager's own scope on the test's scheduler. Not `backgroundScope`: `advanceUntilIdle` does not wait for
     * background work. Not a child of the test either, so its endless collector does not keep the test running.
     */
    private fun TestScope.updateScope() = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())

    private fun TestScope.started(): UpdateManager =
        manager(updateScope()).also {
            it.onAppStart()
            advanceUntilIdle()
        }

    private fun UpdateManager.status() = state.value.status

    @Test
    fun `on start a newer release is found, downloaded on an unmetered network, verified and ready`() =
        runTest {
            downloads.progress = listOf(100, 200)
            val manager = started()
            assertEquals(UpdateStatus.Ready(update), manager.status())
            assertTrue(manager.state.value.showNotice)
            assertEquals(1, source.calls)
            assertEquals(now, preferences.lastCheck.value)
            assertEquals(1, verifier.verified.size)
        }

    @Test
    fun `the start is handled once per process`() =
        runTest {
            val manager = started()
            manager.onAppStart()
            advanceUntilIdle()
            assertEquals(1, source.calls)
            assertEquals(1, downloads.downloads)
        }

    @Test
    fun `no check within 24 hours of the last attempt`() =
        runTest {
            preferences.lastCheck.value = now - Duration.ofHours(23)
            assertEquals(UpdateStatus.Idle, started().status())
            assertEquals(0, source.calls)
        }

    @Test
    fun `no check with the switch off`() =
        runTest {
            preferences.autoCheck.value = false
            assertEquals(UpdateStatus.Idle, started().status())
            assertEquals(0, source.calls)
        }

    @Test
    fun `a build without updates never checks, also not on Check now`() =
        runTest {
            environment.updatesEnabled = false
            val manager = started()
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Unavailable, manager.status())
            assertEquals(0, source.calls)
            assertEquals(0, downloads.cleanUps)
        }

    @Test
    fun `Check now ignores the 24 hours and the switch`() =
        runTest {
            preferences.autoCheck.value = false
            preferences.lastCheck.value = now - Duration.ofMinutes(5)
            val manager = started()
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(1, source.calls)
            assertEquals(UpdateStatus.Ready(update), manager.status())
        }

    @Test
    fun `a failed automatic check is silent but recorded, a failed manual one is shown`() =
        runTest {
            source.answer = Fetched.Failure(UpdateFailure.RATE_LIMITED)
            val manager = started()
            assertEquals(UpdateStatus.Idle, manager.status())
            assertEquals(now, preferences.lastCheck.value)
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Failed(UpdateFailure.RATE_LIMITED), manager.status())
        }

    @Test
    fun `an unusable release is a failure of the check`() =
        runTest {
            source.answer = Fetched.Success(UpdateFixtures.release("v1.1.0", assets = emptyList()))
            val manager = started()
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Failed(UpdateFailure.UNEXPECTED_ANSWER), manager.status())
            source.answer = Fetched.Success(UpdateFixtures.release("v1.1.0", apkSize = UpdateRules.MAX_APK_BYTES * 2))
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Failed(UpdateFailure.TOO_LARGE), manager.status())
        }

    @Test
    fun `no newer release is up to date and removes old downloads`() =
        runTest {
            source.answer = Fetched.Success(UpdateFixtures.release("v1.0.0"))
            val manager = started()
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.UpToDate, manager.status())
            assertEquals(3, downloads.cleanUps)
        }

    @Test
    fun `on a metered network the update waits for Download`() =
        runTest {
            network.unmetered = false
            val manager = started()
            assertEquals(UpdateStatus.Available(update), manager.status())
            assertEquals(0, downloads.downloads)
            manager.download()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update), manager.status())
        }

    @Test
    fun `a failed download is deleted and shown`() =
        runTest {
            downloads.result = { Fetched.Failure(UpdateFailure.TOO_LARGE) }
            val manager = started()
            assertEquals(UpdateStatus.Failed(UpdateFailure.TOO_LARGE), manager.status())
            assertEquals(listOf(update.version), downloads.deleted)
        }

    @Test
    fun `a file that fails verification is deleted and never offered`() =
        runTest {
            verifier.failure = VerificationFailure.SIGNATURE_MISMATCH
            val manager = started()
            assertEquals(
                UpdateStatus.Failed(UpdateFailure.NOT_VERIFIED, VerificationFailure.SIGNATURE_MISMATCH),
                manager.status(),
            )
            assertEquals(listOf(update.version), downloads.deleted)
            assertFalse(manager.state.value.showNotice)
            manager.install()
            advanceUntilIdle()
            assertTrue(installer.installed.isEmpty())
        }

    @Test
    fun `a verified download left by the last run is verified again and offered without a check`() =
        runTest {
            downloads.files[update.version] = StoredUpdate(update, "ab".repeat(32))
            val manager = started()
            assertEquals(UpdateStatus.Ready(update), manager.status())
            assertTrue(manager.state.value.showNotice)
            assertEquals(0, source.calls)
            assertEquals(1, verifier.verified.size)
        }

    @Test
    fun `a check that finds the release already downloaded does not download it again`() =
        runTest {
            preferences.lastCheck.value = now
            downloads.files[update.version] = StoredUpdate(update, "ab".repeat(32))
            verifier.failure = VerificationFailure.CHECKSUM_MISMATCH
            val manager = started()
            verifier.failure = null
            downloads.files[update.version] = StoredUpdate(update, "ab".repeat(32))
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update), manager.status())
            assertEquals(0, downloads.downloads)
        }

    @Test
    fun `Later hides the notice until the next start`() =
        runTest {
            val manager = started()
            manager.later()
            assertFalse(manager.state.value.showNotice)
            assertEquals(UpdateStatus.Ready(update), manager.status())
            // A new process: the download is still there and the notice shows again.
            val next = manager(updateScope())
            next.onAppStart()
            advanceUntilIdle()
            assertTrue(next.state.value.showNotice)
        }

    @Test
    fun `Install without the permission asks for it and installs nothing`() =
        runTest {
            installer.allowed = false
            val manager = started()
            manager.install()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.PERMISSION_NEEDED), manager.status())
            assertTrue(installer.installed.isEmpty())
            installer.allowed = true
            manager.install()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
        }

    @Test
    fun `nothing installs without Install, and Install hands over the verified file`() =
        runTest {
            val manager = started()
            assertTrue(installer.installed.isEmpty())
            manager.install()
            advanceUntilIdle()
            assertEquals(listOf(StoredUpdate(update, "ab".repeat(32))), installer.installed)
            assertEquals(UpdateStatus.Installing(update), manager.status())
        }

    @Test
    fun `a cancelled install keeps the update ready, a rejected one deletes it`() =
        runTest {
            val manager = started()
            manager.install()
            advanceUntilIdle()
            installer.report(InstallOutcome.CANCELLED)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.CANCELLED), manager.status())
            manager.install()
            advanceUntilIdle()
            installer.report(InstallOutcome.INCOMPATIBLE)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Failed(UpdateFailure.INSTALL_REJECTED), manager.status())
            assertEquals(listOf(update.version), downloads.deleted)
        }

    @Test
    fun `a session that cannot start reports at once`() =
        runTest {
            installer.immediate = InstallOutcome.STORAGE
            val manager = started()
            manager.install()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.STORAGE), manager.status())
        }

    @Test
    fun `a request while a step runs is ignored`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            source.gate = gate
            val manager = started()
            assertEquals(UpdateStatus.Checking, manager.status())
            manager.checkNow()
            manager.install()
            advanceUntilIdle()
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(1, source.calls)
            assertEquals(UpdateStatus.Ready(update), manager.status())
        }

    // An unexpected error in any step ends in a state, never in a crash (review of PR 142).

    @Test
    fun `an unexpected error in the automatic check is silent, in Check now it is shown`() =
        runTest {
            source.error = IllegalStateException("parser bug")
            val manager = started()
            assertEquals(UpdateStatus.Idle, manager.status())
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Failed(UpdateFailure.INTERNAL), manager.status())
            source.error = null
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update), manager.status())
        }

    @Test
    fun `a time of the last check that cannot be stored does not stop the check at start`() =
        runTest {
            preferences.writeError = IOException("settings cannot be written")
            val manager = started()
            assertEquals(UpdateStatus.Ready(update), manager.status())
            assertEquals(null, preferences.lastCheck.value)
        }

    @Test
    fun `an unexpected error while downloading is a failure and the file is deleted`() =
        runTest {
            downloads.error = IllegalStateException("disk gone")
            val manager = started()
            assertEquals(UpdateStatus.Failed(UpdateFailure.INTERNAL), manager.status())
            assertEquals(listOf(update.version), downloads.deleted)
        }

    @Test
    fun `an unexpected error while verifying is a failure, the file is deleted and never offered`() =
        runTest {
            verifier.error = SecurityException("package manager")
            val manager = started()
            assertEquals(UpdateStatus.Failed(UpdateFailure.INTERNAL), manager.status())
            assertEquals(listOf(update.version), downloads.deleted)
            manager.install()
            advanceUntilIdle()
            assertTrue(installer.installed.isEmpty())
        }

    @Test
    fun `an unexpected error of the installer leaves the update ready to try again`() =
        runTest {
            installer.error = IllegalStateException("session could not be opened")
            val manager = started()
            manager.install()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.FAILED), manager.status())
            installer.error = null
            manager.install()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
        }

    @Test
    fun `a cancelled step is not turned into a failure`() =
        runTest {
            source.gate = CompletableDeferred()
            val scope = updateScope()
            val manager = manager(scope)
            manager.onAppStart()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Checking, manager.status())
            scope.cancel()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Checking, manager.status())
        }

    // An install that never sends a result does not stay "Installing" (review of PR 142).

    private fun TestScope.installing(): UpdateManager =
        started().also {
            it.install()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), it.status())
        }

    @Test
    fun `back in front, an install whose session stopped moving is abandoned and ready again`() =
        runTest {
            val manager = installing()
            val session = InstallSession(7, 0.8f)
            installer.sessions = listOf(session, session)
            manager.onForeground()
            advanceTimeBy(UpdateRules.INSTALL_STALL_WINDOW.toMillis() - 1)
            runCurrent()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.INTERRUPTED), manager.status())
            assertEquals(listOf(session), installer.abandoned)
            manager.install()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
        }

    @Test
    fun `an install whose session is gone without a result is ready again`() =
        runTest {
            val manager = installing()
            installer.sessions = listOf(null)
            manager.onForeground()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.INTERRUPTED), manager.status())
            assertTrue(installer.abandoned.isEmpty())
        }

    @Test
    fun `an install that is moving is left alone`() =
        runTest {
            val manager = installing()
            installer.sessions = listOf(InstallSession(7, 0.5f), InstallSession(7, 0.9f))
            manager.onForeground()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            assertTrue(installer.abandoned.isEmpty())
        }

    /** An install that is watched, and a result for it half-way through the wait. */
    private fun TestScope.cancelledWhileWatched(): UpdateManager =
        installing().also {
            installer.sessions = listOf(InstallSession(7, 0.8f))
            it.onForeground()
            advanceTimeBy(UpdateRules.INSTALL_STALL_WINDOW.toMillis() / 2)
            installer.report(InstallOutcome.CANCELLED)
            runCurrent()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.CANCELLED), it.status())
        }

    @Test
    fun `a result that comes while waiting settles the install and ends the wait`() =
        runTest {
            val manager = cancelledWhileWatched()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.CANCELLED), manager.status())
            assertTrue(installer.abandoned.isEmpty())
            assertEquals(1, installer.sessionQueries)
        }

    @Test
    fun `Install works at once after a result that came while waiting`() =
        runTest {
            val manager = cancelledWhileWatched()
            val before = currentTime
            manager.install()
            runCurrent()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            assertEquals(2, installer.installed.size)
            assertEquals(before, currentTime)
        }

    @Test
    fun `Check now works at once after a result that came while waiting`() =
        runTest {
            val manager = cancelledWhileWatched()
            val before = currentTime
            manager.checkNow()
            runCurrent()
            assertEquals(2, source.calls)
            assertEquals(UpdateStatus.Ready(update), manager.status())
            assertEquals(before, currentTime)
        }

    @Test
    fun `Check now during an install returns at once, checks nothing and leaves a moving install alone`() =
        runTest {
            val manager = installing()
            installer.sessions = listOf(InstallSession(7, 0.5f), InstallSession(7, 0.9f))
            manager.checkNow()
            runCurrent()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            assertEquals(1, source.calls)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            assertEquals(1, source.calls)
            assertTrue(installer.abandoned.isEmpty())
        }

    @Test
    fun `Check now during a stalled install makes it ready again after the wait`() =
        runTest {
            val manager = installing()
            installer.sessions = listOf(InstallSession(7, 0.8f))
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.INTERRUPTED), manager.status())
            assertEquals(1, source.calls)
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(2, source.calls)
        }

    @Test
    fun `overlapping calls start one wait`() =
        runTest {
            val manager = installing()
            val session = InstallSession(7, 0.8f)
            installer.sessions = listOf(session)
            manager.onForeground()
            runCurrent()
            manager.onForeground()
            manager.checkNow()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.INTERRUPTED), manager.status())
            // One watch: before, after, and once more in the turn.
            assertEquals(3, installer.sessionQueries)
            assertEquals(listOf(session), installer.abandoned)
        }

    @Test
    fun `coming to the front without an install asks nothing`() =
        runTest {
            val manager = started()
            manager.onForeground()
            advanceUntilIdle()
            assertEquals(0, installer.sessionQueries)
            assertEquals(UpdateStatus.Ready(update), manager.status())
        }

    // An install result counts only for its own session (third review of PR 142).

    @Test
    fun `a late result of an abandoned session does not change a new attempt`() =
        runTest {
            val manager = installing()
            val first = InstallSession(1, 0.8f)
            installer.sessions = listOf(first)
            manager.onForeground()
            advanceUntilIdle()
            assertEquals(listOf(first), installer.abandoned)
            manager.install()
            advanceUntilIdle()
            assertEquals(2, installer.committedSessionId())
            installer.report(InstallOutcome.CANCELLED, sessionId = 1)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
        }

    @Test
    fun `the result of the current session still settles the install`() =
        runTest {
            val manager = installing()
            installer.report(InstallOutcome.CANCELLED, sessionId = installer.committedSessionId())
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.CANCELLED), manager.status())
        }

    @Test
    fun `a result that does not name its session still settles the install`() =
        runTest {
            val manager = installing()
            installer.report(InstallOutcome.BLOCKED, sessionId = null)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.BLOCKED), manager.status())
        }

    // The watch takes the turn only to apply a stall that still holds (third review of PR 142).

    /** Install held in its step (the turn is busy), and a watch that found it stalled and waits for the turn. */
    private fun TestScope.watchWaitingForTheTurn(
        session: InstallSession?,
    ): Pair<UpdateManager, CompletableDeferred<Unit>> {
        val manager = started()
        val gate = CompletableDeferred<Unit>()
        installer.gate = gate
        installer.sessions = listOf(session)
        manager.install()
        runCurrent()
        assertEquals(UpdateStatus.Installing(update), manager.status())
        manager.onForeground()
        advanceUntilIdle()
        return manager to gate
    }

    @Test
    fun `a result that comes while the watch waits for the turn is not undone`() =
        runTest {
            val stalled = InstallSession(1, 0.8f)
            val (manager, gate) = watchWaitingForTheTurn(stalled)
            installer.report(InstallOutcome.CANCELLED)
            runCurrent()
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.CANCELLED), manager.status())
            assertTrue(installer.abandoned.isEmpty())
        }

    @Test
    fun `a new session committed while the watch waits for the turn is not given up`() =
        runTest {
            val (manager, gate) = watchWaitingForTheTurn(null)
            // The install in the busy turn commits its session; the watch saw none.
            installer.sessions = listOf(InstallSession(1, 0.1f))
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            assertTrue(installer.abandoned.isEmpty())
        }
}
