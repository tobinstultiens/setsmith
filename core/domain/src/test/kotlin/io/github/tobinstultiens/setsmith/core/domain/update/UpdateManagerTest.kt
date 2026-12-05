package io.github.tobinstultiens.setsmith.core.domain.update

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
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
    fun `no check within 24 hours of the last attempt, with the switch off, or in a build without updates`() =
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
}
