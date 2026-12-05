package io.github.tobinstultiens.setsmith.core.data.update

import io.github.tobinstultiens.setsmith.core.data.update.TestHttpServer.Companion.redirect
import io.github.tobinstultiens.setsmith.core.data.update.TestHttpServer.Companion.respond
import io.github.tobinstultiens.setsmith.core.domain.update.Fetched
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFailure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.ServerSocket
import java.net.URL

/** The updater's network access against a local server: answers, failures, redirects and limits (UPD-01). */
@RunWith(RobolectricTestRunner::class)
class HttpFetcherTest {
    private val server = TestHttpServer()
    private val loopback = UrlPolicy(setOf("127.0.0.1", "localhost"), allowLoopbackHttp = true)
    private val fetcher = HttpFetcher(loopback, "Setsmith/1.2.3", connectTimeoutMs = 2_000, readTimeoutMs = 500)
    private val endpoint = UpdateEndpoint(server.url("/repos/latest"), loopback)
    private val source = GitHubReleaseSource(endpoint, fetcher, Dispatchers.IO)

    @After
    fun stop() = server.close()

    private fun text(
        path: String,
        maxBytes: Long = 1_000,
        using: HttpFetcher = fetcher,
    ): Fetched<String> =
        using.get(server.url(path), "text/plain", maxBytes) { body, _ -> body.readBytes().decodeToString() }

    @Test
    fun `the latest release is read from GitHub's answer`() {
        server["/repos/latest"] =
            TestHttpServer.Route { respond(it, 200, javaClass.getResource("/update/latest-release.json")!!.readText()) }
        val release = (runBlocking { source.latestRelease() } as Fetched.Success).value
        assertEquals("v0.2.0", release.tagName)
        assertFalse(release.draft)
        assertFalse(release.prerelease)
        assertTrue(release.notes.startsWith("## What's Changed"))
        assertEquals(
            listOf("setsmith-0.2.0-mapping.txt", "setsmith-0.2.0.apk", "setsmith-0.2.0.apk.sha256"),
            release.assets.map { it.name },
        )
        assertEquals(8_579_029L, release.assets[1].sizeBytes)
        assertEquals(
            "https://github.com/tobinstultiens/setsmith/releases/download/v0.2.0/setsmith-0.2.0.apk",
            release.assets[1].downloadUrl,
        )
    }

    @Test
    fun `the request says only who asks and what it accepts`() {
        server["/repos/latest"] = TestHttpServer.Route { respond(it, 200, "{}") }
        runBlocking { source.latestRelease() }
        val headers = server.requests.single().headers
        assertEquals(listOf("Setsmith/1.2.3"), headers["user-agent"])
        assertEquals(listOf("application/vnd.github+json"), headers["accept"])
        assertFalse(headers.containsKey("authorization"))
        assertFalse(headers.containsKey("cookie"))
    }

    @Test
    fun `garbage and an answer that is no release are unexpected`() {
        listOf("<html>oops</html>", "{}", """{"tag_name": "v1.0.0"}""", "").forEach { body ->
            server["/repos/latest"] = TestHttpServer.Route { respond(it, 200, body) }
            assertEquals(body, Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER), runBlocking { source.latestRelease() })
        }
    }

    @Test
    fun `GitHub's rate limit is recognised`() {
        server["/a"] = TestHttpServer.Route { respond(it, 403, "{}", mapOf("X-RateLimit-Remaining" to "0")) }
        server["/b"] = TestHttpServer.Route { respond(it, 403, "{}", mapOf("Retry-After" to "60")) }
        server["/c"] = TestHttpServer.Route { respond(it, 429, "{}") }
        server["/d"] = TestHttpServer.Route { respond(it, 403, "{}") }
        assertEquals(Fetched.Failure(UpdateFailure.RATE_LIMITED), text("/a"))
        assertEquals(Fetched.Failure(UpdateFailure.RATE_LIMITED), text("/b"))
        assertEquals(Fetched.Failure(UpdateFailure.RATE_LIMITED), text("/c"))
        assertEquals(Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER), text("/d"))
    }

    @Test
    fun `not found and server errors`() {
        server["/err"] = TestHttpServer.Route { respond(it, 500, "") }
        assertEquals(Fetched.Failure(UpdateFailure.NOT_FOUND), text("/missing"))
        assertEquals(Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER), text("/err"))
    }

    @Test
    fun `a slow answer times out`() {
        server["/slow"] =
            TestHttpServer.Route {
                Thread.sleep(2_000)
                respond(it, 200, "late")
            }
        assertEquals(Fetched.Failure(UpdateFailure.TIMEOUT), text("/slow"))
    }

    @Test
    fun `no server is offline`() {
        val closedPort = ServerSocket(0).use { it.localPort }
        val result = fetcher.get("http://127.0.0.1:$closedPort/", "text/plain", 10) { _, _ -> "" }
        assertEquals(Fetched.Failure(UpdateFailure.OFFLINE), result)
    }

    @Test
    fun `a redirect to an allowed host is followed with the same headers`() {
        server["/from"] = redirect("http://localhost:${server.port}/to")
        server["/to"] = TestHttpServer.Route { respond(it, 200, "arrived") }
        assertEquals(Fetched.Success("arrived"), text("/from"))
        assertEquals(listOf("/from", "/to"), server.requests.map { it.path })
        server.requests.forEach { assertEquals(listOf("Setsmith/1.2.3"), it.headers["user-agent"]) }
    }

    @Test
    fun `a redirect to another host is refused without opening it`() {
        server["/from"] = redirect("https://evil.example.com/setsmith.apk")
        assertEquals(Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER), text("/from"))
        assertEquals(1, server.requests.size)
    }

    @Test
    fun `a redirect to plain http on a GitHub host is refused`() {
        val github =
            HttpFetcher(UrlPolicy(loopback.allowedHosts + "github.com", allowLoopbackHttp = true), "Setsmith/1")
        server["/from"] = redirect("http://github.com/tobinstultiens/setsmith/releases/download/v1.0.0/a.apk")
        assertEquals(Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER), text("/from", using = github))
    }

    @Test
    fun `endless redirects stop`() {
        server["/loop"] = redirect("/loop")
        assertEquals(Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER), text("/loop"))
        assertEquals(HttpFetcher.MAX_REDIRECTS + 1, server.requests.size)
    }

    @Test
    fun `a body over the limit is refused by its length and while it is read`() {
        val big = ByteArray(2_000)
        server["/stated"] = TestHttpServer.Route { respond(it, 200, big) }
        server["/chunked"] = TestHttpServer.Route { respond(it, 200, big, chunked = true) }
        assertEquals(Fetched.Failure(UpdateFailure.TOO_LARGE), text("/stated", maxBytes = 1_000))
        assertEquals(Fetched.Failure(UpdateFailure.TOO_LARGE), text("/chunked", maxBytes = 1_000))
        assertEquals(2_000, (text("/chunked", maxBytes = 2_000) as Fetched.Success).value.length)
    }

    @Test
    fun `the GitHub policy allows only HTTPS to GitHub's own hosts`() {
        val github = UrlPolicy.GITHUB
        listOf(
            "https://api.github.com/repos/tobinstultiens/setsmith/releases/latest",
            "https://github.com/tobinstultiens/setsmith/releases/download/v0.2.0/setsmith-0.2.0.apk",
            "https://release-assets.githubusercontent.com/github-production-release-asset/1/2?sig=x",
            "https://objects.githubusercontent.com/x",
            "https://GITHUB.com:443/x",
        ).forEach { assertTrue(it, github.allows(URL(it))) }
        listOf(
            "http://api.github.com/repos",
            "https://api.github.com:8443/repos",
            "https://user:pw@github.com/x",
            "https://github.com.evil.com/x",
            "https://evilgithub.com/x",
            "https://gist.github.com/x",
            "ftp://github.com/x",
            "http://localhost/x",
            "https://127.0.0.1/x",
        ).forEach { assertFalse(it, github.allows(URL(it))) }
    }

    @Test
    fun `the loopback policy allows plain http only to this device`() {
        val policy = UrlPolicy(setOf("localhost", "example.com"), allowLoopbackHttp = true)
        assertTrue(policy.allows(URL("http://localhost:8080/x")))
        assertFalse(policy.allows(URL("http://example.com/x")))
        assertTrue(policy.allows(URL("https://example.com/x")))
    }
}
