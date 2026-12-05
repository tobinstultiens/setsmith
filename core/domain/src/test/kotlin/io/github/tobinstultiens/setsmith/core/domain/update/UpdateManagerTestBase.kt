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

/** The fakes and helpers the [UpdateManager] tests share. */
abstract class UpdateManagerTestBase {
    protected val now = Instant.parse("2026-12-05T10:00:00Z")
    protected val environment = FakeUpdateEnvironment()
    protected val source = FakeReleaseSource(Fetched.Success(UpdateFixtures.release("v1.1.0")))
    protected val downloads = FakeUpdateDownloads()
    protected val verifier = FakeUpdateVerifier()
    protected val installer = FakeUpdateInstaller()
    protected val preferences = FakeUpdatePreferences()
    protected val network = FakeNetworkMonitor()
    protected val update = UpdateFixtures.update(AppVersion(1, 1, 0))

    protected fun manager(scope: CoroutineScope) =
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
    protected fun TestScope.updateScope() = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())

    protected fun TestScope.started(): UpdateManager =
        manager(updateScope()).also {
            it.onAppStart()
            advanceUntilIdle()
        }

    protected fun UpdateManager.status() = state.value.status
}
