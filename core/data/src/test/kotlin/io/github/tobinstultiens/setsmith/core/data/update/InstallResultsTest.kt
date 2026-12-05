package io.github.tobinstultiens.setsmith.core.data.update

import android.content.Intent
import android.content.pm.PackageInstaller
import io.github.tobinstultiens.setsmith.core.domain.update.InstallOutcome
import io.github.tobinstultiens.setsmith.core.domain.update.InstallResult
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An install status broadcast carries its session to the update (UPD-01, third review of PR 142). */
@RunWith(RobolectricTestRunner::class)
class InstallResultsTest {
    @Test
    fun `the session of a status broadcast is read, and none when it does not say`() {
        val withSession = Intent(InstallResultReceiver.ACTION).putExtra(PackageInstaller.EXTRA_SESSION_ID, 42)
        assertEquals(42, sessionIdOf(withSession))
        assertNull(sessionIdOf(Intent(InstallResultReceiver.ACTION)))
    }

    @Test
    fun `a reported result keeps its session`() =
        runBlocking {
            val results = InstallResults()
            val next = async(start = CoroutineStart.UNDISPATCHED) { results.flow.first() }
            results.report(InstallOutcome.CANCELLED, 42)
            assertEquals(InstallResult(InstallOutcome.CANCELLED, 42), next.await())
        }
}
