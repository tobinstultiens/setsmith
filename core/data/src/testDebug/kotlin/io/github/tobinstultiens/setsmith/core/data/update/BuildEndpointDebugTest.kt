package io.github.tobinstultiens.setsmith.core.data.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** The debug variant: inert against GitHub, and pointed at a test endpoint only by its override file. */
@RunWith(RobolectricTestRunner::class)
class BuildEndpointDebugTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file = File(context.filesDir, BuildEndpoint.OVERRIDE_FILE)

    @After
    fun clear() {
        file.delete()
    }

    @Test
    fun `without an override the debug build has no endpoint`() {
        assertTrue(BuildEndpoint.HAS_OVERRIDE)
        assertNull(BuildEndpoint.resolve(context))
    }

    @Test
    fun `an override on this device may use plain http, and only its own host is allowed`() {
        file.writeText("http://localhost:8080/latest.json\n")
        val endpoint = BuildEndpoint.resolve(context)!!
        assertEquals("http://localhost:8080/latest.json", endpoint.latestReleaseUrl)
        assertEquals(setOf("localhost"), endpoint.policy.allowedHosts)
    }

    @Test
    fun `an override elsewhere over plain http or a broken one is ignored`() {
        file.writeText("http://example.com/latest.json")
        assertNull(BuildEndpoint.resolve(context))
        file.writeText("not a url")
        assertNull(BuildEndpoint.resolve(context))
    }
}
