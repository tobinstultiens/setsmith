package io.github.tobinstultiens.setsmith.core.data.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Runs with the release variant only (`testReleaseUnitTest`, part of `./gradlew test`): the release build has no
 * endpoint override. Even the debug build's override file changes nothing, and only GitHub's hosts over HTTPS are
 * allowed.
 */
@RunWith(RobolectricTestRunner::class)
class BuildEndpointReleaseTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `the release variant has no override`() {
        assertFalse(BuildEndpoint.HAS_OVERRIDE)
        File(context.filesDir, "update_endpoint_override").writeText("http://localhost:8080/latest.json")
        assertEquals(UpdateEndpoint.GitHub, BuildEndpoint.resolve(context))
        assertEquals(
            "https://api.github.com/repos/tobinstultiens/setsmith/releases/latest",
            BuildEndpoint.resolve(context)?.latestReleaseUrl,
        )
        assertFalse(BuildEndpoint.resolve(context)!!.policy.allowLoopbackHttp)
    }

    @Test
    fun `the release variant contains no class that reads an override`() {
        val members = BuildEndpoint::class.java.declaredFields.map { it.name }
        assertFalse(members.toString(), members.contains("OVERRIDE_FILE"))
    }
}
