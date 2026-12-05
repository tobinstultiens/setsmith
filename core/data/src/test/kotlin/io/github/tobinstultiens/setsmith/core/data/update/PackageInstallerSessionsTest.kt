package io.github.tobinstultiens.setsmith.core.data.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.security.MessageDigest

/**
 * [PackageInstallerSessions] against Robolectric's package installer (UPD-01): a session for this app's own package,
 * the file written into it with its SHA-256, commit, progress, and abandon (also of a session that is gone).
 */
@RunWith(RobolectricTestRunner::class)
class PackageInstallerSessionsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val installer = context.packageManager.packageInstaller
    private val sessions = PackageInstallerSessions(context)

    @Test
    fun `a session is made for this app, written with the file's checksum, and committed`() {
        val bytes = "an apk".encodeToByteArray()
        val apk = folder.newFile("update.apk").apply { writeBytes(bytes) }
        val id = sessions.create(apk.length())
        val info = installer.getSessionInfo(id)
        assertNotNull(info)
        assertEquals(context.packageName, info!!.appPackageName)
        assertEquals(MessageDigest.getInstance("SHA-256").digest(bytes).toHex(), sessions.write(id, apk))
        sessions.commit(id)
        assertNotNull(sessions.progress(id))
    }

    @Test
    fun `progress follows the system, and an abandoned session is gone`() {
        val id = sessions.create(1)
        shadowOf(installer).setSessionProgress(id, 0.5f)
        assertEquals(0.5f, sessions.progress(id)!!, 0f)
        sessions.abandon(id)
        assertNull(sessions.progress(id))
        assertNull(installer.getSessionInfo(id))
    }

    @Test
    fun `abandoning a session that is gone does nothing`() {
        sessions.abandon(12_345)
        assertNull(sessions.progress(12_345))
    }
}
