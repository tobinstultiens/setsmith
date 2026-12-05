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

/** The install of an update, its watch and the session its results belong to (UPD-01). */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateInstallTest : UpdateManagerTestBase() {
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

    // An install result counts only for its own session (third and fourth review of PR 142). Each test below is one
    // moment at which a late result of an abandoned session (1) can arrive.

    /** The first attempt (session 1) stalled and the watch abandoned it: the update is ready again. */
    private fun TestScope.firstAttemptAbandoned(): UpdateManager {
        val manager = installing()
        val first = InstallSession(1, 0.8f)
        installer.sessions = listOf(first)
        manager.onForeground()
        advanceUntilIdle()
        assertEquals(listOf(first), installer.abandoned)
        assertEquals(null, installer.committedSessionId())
        assertEquals(UpdateStatus.Ready(update, InstallProblem.INTERRUPTED), manager.status())
        return manager
    }

    @Test
    fun `a late result of an abandoned session before Install is tapped again changes nothing`() =
        runTest {
            val manager = firstAttemptAbandoned()
            installer.report(InstallOutcome.CANCELLED, sessionId = 1)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.INTERRUPTED), manager.status())
        }

    @Test
    fun `a late result of an abandoned session while the new attempt creates and writes its session is ignored`() =
        runTest {
            val manager = firstAttemptAbandoned()
            val gate = CompletableDeferred<Unit>()
            installer.gate = gate
            manager.install()
            runCurrent()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            assertEquals(null, installer.committedSessionId())
            installer.report(InstallOutcome.CANCELLED, sessionId = 1)
            runCurrent()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            assertEquals(2, installer.committedSessionId())
        }

    @Test
    fun `a late result of an abandoned session after the new attempt committed is ignored`() =
        runTest {
            val manager = firstAttemptAbandoned()
            manager.install()
            advanceUntilIdle()
            assertEquals(2, installer.committedSessionId())
            installer.report(InstallOutcome.CANCELLED, sessionId = 1)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
        }

    @Test
    fun `late results after the new attempt's own result change nothing, also for the attempt after it`() =
        runTest {
            val manager = firstAttemptAbandoned()
            manager.install()
            advanceUntilIdle()
            installer.report(InstallOutcome.CANCELLED, sessionId = 2)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.CANCELLED), manager.status())
            installer.report(InstallOutcome.FAILED, sessionId = 1)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.CANCELLED), manager.status())
            // The third attempt, while it writes: session 2 finished with its own result and is not abandoned, so
            // only the start of the new attempt makes its results stop counting.
            val gate = CompletableDeferred<Unit>()
            installer.gate = gate
            manager.install()
            runCurrent()
            installer.report(InstallOutcome.CANCELLED, sessionId = 2)
            runCurrent()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(3, installer.committedSessionId())
            installer.report(InstallOutcome.CANCELLED, sessionId = 1)
            installer.report(InstallOutcome.CANCELLED, sessionId = 2)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
        }

    @Test
    fun `late results of two abandoned sessions do not change the third attempt`() =
        runTest {
            val manager = firstAttemptAbandoned()
            manager.install()
            advanceUntilIdle()
            val second = InstallSession(2, 0.5f)
            installer.sessions = listOf(second)
            manager.onForeground()
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.INTERRUPTED), manager.status())
            assertEquals(second, installer.abandoned.last())
            manager.install()
            advanceUntilIdle()
            installer.report(InstallOutcome.CANCELLED, sessionId = 1)
            installer.report(InstallOutcome.CANCELLED, sessionId = 2)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Installing(update), manager.status())
            installer.report(InstallOutcome.CANCELLED, sessionId = 3)
            advanceUntilIdle()
            assertEquals(UpdateStatus.Ready(update, InstallProblem.CANCELLED), manager.status())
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
