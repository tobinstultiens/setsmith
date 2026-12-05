package io.github.tobinstultiens.setsmith.core.data.update

import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.domain.update.AppVersion
import io.github.tobinstultiens.setsmith.core.domain.update.InstallOutcome
import io.github.tobinstultiens.setsmith.core.domain.update.InstallSession
import io.github.tobinstultiens.setsmith.core.domain.update.StoredUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFixtures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * The installer's handling of its session (UPD-01, review of PR 142): a session that is not committed is abandoned,
 * whatever ends it, and an unexpected exception goes on to the caller instead of leaving a session behind.
 */
@RunWith(RobolectricTestRunner::class)
class PackageInstallerUpdateInstallerTest {
    @get:Rule
    val folder = TemporaryFolder()

    /**
     * Throws at the step named in [failAt]; records what happens to sessions, and at each step what [observe]
     * answers (the installer's committed session at that moment) in [seen].
     */
    private class FakeSessions : InstallSessions {
        var failAt: String? = null
        var observe: (() -> Int?)? = null
        val seen = mutableListOf<Pair<String, Int?>>()
        var failure: Exception = IllegalStateException("unexpected")
        var progress: Float? = 0.8f
        val created = mutableListOf<Int>()
        val committed = mutableListOf<Int>()
        val abandoned = mutableListOf<Int>()

        private fun step(name: String) {
            observe?.let { seen += name to it() }
            if (failAt == name) throw failure
        }

        override fun create(size: Long): Int {
            step("create")
            return (created.size + 1).also { created += it }
        }

        override fun write(
            id: Int,
            apk: File,
        ): String {
            step("write")
            return sha256Of(apk)!!
        }

        override fun commit(id: Int) {
            step("commit")
            committed += id
        }

        override fun abandon(id: Int) {
            abandoned += id
        }

        override fun progress(id: Int): Float? = progress
    }

    private val update = UpdateFixtures.update(AppVersion(1, 1, 0))
    private val bytes = "an apk".encodeToByteArray()
    private val sha = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
    private val sessions = FakeSessions()

    private fun installer(): PackageInstallerUpdateInstaller {
        val files = UpdateFiles(folder.root)
        files.apk(update.version).writeBytes(bytes)
        return PackageInstallerUpdateInstaller(
            ApplicationProvider.getApplicationContext(),
            files,
            InstallResults(),
            sessions,
            Dispatchers.IO,
        )
    }

    private fun install(expected: String = sha): InstallOutcome? =
        runBlocking { installer().install(StoredUpdate(update, expected)) }

    @Test
    fun `a verified file is committed and its session is not abandoned`() {
        val installer = installer()
        assertNull(runBlocking { installer.install(StoredUpdate(update, sha)) })
        assertEquals(listOf(1), sessions.committed)
        assertEquals(1, installer.committedSessionId())
        assertTrue(sessions.abandoned.isEmpty())
        assertEquals(InstallSession(1, 0.8f), runBlocking { installer.committedSession() })
        sessions.progress = null
        assertNull(runBlocking { installer.committedSession() })
    }

    @Test
    fun `nothing is committed before an install, so there is no session to look at`() {
        assertNull(runBlocking { installer().committedSession() })
    }

    @Test
    fun `a session that cannot be created leaves nothing to abandon`() {
        sessions.failAt = "create"
        sessions.failure = IOException("no space")
        assertEquals(InstallOutcome.STORAGE, install())
        sessions.failure = SecurityException("not allowed")
        assertEquals(InstallOutcome.BLOCKED, install())
        assertTrue(sessions.abandoned.isEmpty())
    }

    @Test
    fun `a file that changed since it was verified is abandoned as invalid`() {
        assertEquals(InstallOutcome.INVALID, install(expected = "00".repeat(32)))
        assertEquals(listOf(1), sessions.abandoned)
        assertTrue(sessions.committed.isEmpty())
    }

    @Test
    fun `a documented failure while opening, writing or committing abandons the session`() {
        sessions.failAt = "write"
        sessions.failure = IOException("no space")
        assertEquals(InstallOutcome.STORAGE, install())
        sessions.failAt = "commit"
        sessions.failure = SecurityException("blocked")
        assertEquals(InstallOutcome.BLOCKED, install())
        assertEquals(listOf(1, 2), sessions.abandoned)
        assertTrue(sessions.committed.isEmpty())
    }

    @Test
    fun `an unexpected exception while opening, writing or committing abandons the session and goes on`() {
        listOf("write", "commit").forEach { step ->
            sessions.failAt = step
            sessions.failure = IllegalStateException("session closed under us")
            assertThrows(IllegalStateException::class.java) { install() }
        }
        assertEquals(listOf(1, 2), sessions.abandoned)
        assertTrue(sessions.committed.isEmpty())
    }

    @Test
    fun `abandoning a stalled session gives it up`() {
        runBlocking { installer().abandon(InstallSession(5, 0.8f)) }
        assertEquals(listOf(5), sessions.abandoned)
    }

    // Only the session of the attempt in progress counts (fourth review of PR 142).

    @Test
    fun `a second install forgets the first session from its start until its own commit`() {
        val installer = installer()
        val stored = StoredUpdate(update, sha)
        assertNull(runBlocking { installer.install(stored) })
        assertEquals(1, installer.committedSessionId())
        sessions.observe = { installer.committedSessionId() }
        assertNull(runBlocking { installer.install(stored) })
        // Creating, writing (copy and hash), and the moment of the commit: never session 1.
        assertEquals(listOf("create" to null, "write" to null, "commit" to 2), sessions.seen)
        assertEquals(2, installer.committedSessionId())
    }

    @Test
    fun `an abandoned session is forgotten, the abandon of another one is not`() {
        val installer = installer()
        assertNull(runBlocking { installer.install(StoredUpdate(update, sha)) })
        runBlocking { installer.abandon(InstallSession(5, 0.1f)) }
        assertEquals(1, installer.committedSessionId())
        runBlocking { installer.abandon(InstallSession(1, 0.8f)) }
        assertNull(installer.committedSessionId())
    }

    @Test
    fun `a second install that fails leaves no session that counts`() {
        val installer = installer()
        assertNull(runBlocking { installer.install(StoredUpdate(update, sha)) })
        sessions.failAt = "write"
        sessions.failure = IOException("no space")
        assertEquals(InstallOutcome.STORAGE, runBlocking { installer.install(StoredUpdate(update, sha)) })
        assertNull(installer.committedSessionId())
        sessions.failAt = "create"
        assertEquals(InstallOutcome.STORAGE, runBlocking { installer.install(StoredUpdate(update, sha)) })
        assertNull(installer.committedSessionId())
    }
}
