package io.github.tobinstultiens.setsmith.core.data.update

import io.github.tobinstultiens.setsmith.core.data.update.TestHttpServer.Companion.respond
import io.github.tobinstultiens.setsmith.core.domain.update.AppVersion
import io.github.tobinstultiens.setsmith.core.domain.update.AvailableUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.Fetched
import io.github.tobinstultiens.setsmith.core.domain.update.ReleaseAsset
import io.github.tobinstultiens.setsmith.core.domain.update.StoredUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFailure
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.security.MessageDigest

/** Downloading into the private cache: temporary name, rename, size limit, checksum file, clean-up (UPD-01). */
@RunWith(RobolectricTestRunner::class)
class FileUpdateDownloadsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = TestHttpServer()
    private val dir by lazy { folder.root.resolve("updates") }
    private val files by lazy { UpdateFiles(dir) }
    private val fetcher =
        HttpFetcher(UrlPolicy(setOf("127.0.0.1"), allowLoopbackHttp = true), "Setsmith/1.0.0", 2_000, 2_000)
    private val downloads by lazy { FileUpdateDownloads(files, fetcher, Dispatchers.IO) }
    private val apkBytes = ByteArray(700_000) { (it % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(apkBytes).toHex()
    private val version = AppVersion(1, 1, 0)
    private val installed = AppVersion(1, 0, 0).versionCode

    @After
    fun stop() = server.close()

    private fun update(
        version: AppVersion = this.version,
        apkPath: String = "/apk",
        sumPath: String = "/sum",
    ) = AvailableUpdate(
        version,
        "Notes",
        ReleaseAsset(UpdateRules.apkName(version), apkBytes.size.toLong(), server.url(apkPath)),
        ReleaseAsset(UpdateRules.checksumName(version), 85, server.url(sumPath)),
    )

    private fun serve(
        apk: ByteArray = apkBytes,
        sum: String = "$sha  setsmith-1.1.0.apk\n",
    ) {
        server["/apk"] = TestHttpServer.Route { respond(it, 200, apk) }
        server["/sum"] = TestHttpServer.Route { respond(it, 200, sum) }
    }

    private fun names() = dir.list().orEmpty().sorted()

    @Test
    fun `a download ends as the APK and its description, with progress and no temporary file`() =
        runBlocking {
            serve()
            val progress = mutableListOf<Long>()
            val result = downloads.download(update()) { progress += it }
            assertEquals(Fetched.Success(StoredUpdate(update(), sha)), result)
            assertEquals(listOf("setsmith-1.1.0.apk", "setsmith-1.1.0.json"), names())
            assertTrue(files.apk(version).readBytes().contentEquals(apkBytes))
            assertEquals(apkBytes.size.toLong(), progress.last())
            assertTrue(progress.size > 1)
            assertEquals(progress, progress.sorted())
            // A later start finds it again.
            assertEquals(StoredUpdate(update(), sha), downloads.stored(installed))
        }

    @Test
    fun `a checksum file that is not one leaves nothing behind`() =
        runBlocking {
            serve(sum = "<html>not found</html>")
            assertEquals(Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER), downloads.download(update()) {})
            assertEquals(emptyList<String>(), names())
        }

    @Test
    fun `an APK over the size limit is stopped and removed`() =
        runBlocking {
            val big = ByteArray((UpdateRules.MAX_APK_BYTES + 1).toInt())
            server["/apk"] = TestHttpServer.Route { respond(it, 200, big, chunked = true) }
            server["/sum"] = TestHttpServer.Route { respond(it, 200, "$sha  x") }
            assertEquals(Fetched.Failure(UpdateFailure.TOO_LARGE), downloads.download(update()) {})
            assertEquals(emptyList<String>(), names())
        }

    @Test
    fun `a broken connection leaves no file under the final name`() =
        runBlocking {
            server["/apk"] =
                TestHttpServer.Route {
                    it.sendResponseHeaders(200, apkBytes.size.toLong())
                    it.responseBody.write(apkBytes, 0, 1000)
                    it.responseBody.flush()
                    it.close()
                }
            server["/sum"] = TestHttpServer.Route { respond(it, 200, "$sha  x") }
            val result = downloads.download(update()) {}
            assertTrue(result is Fetched.Failure)
            assertFalse(files.apk(version).exists())
            assertNull(downloads.stored(installed))
        }

    @Test
    fun `storage that cannot be written fails as storage`() =
        runBlocking {
            serve()
            dir.parentFile!!.mkdirs()
            dir.writeText("a file where the directory should be")
            assertEquals(Fetched.Failure(UpdateFailure.STORAGE), downloads.download(update()) {})
        }

    @Test
    fun `an unfinished download from a process that died is not offered and is removed on start`() =
        runBlocking {
            dir.mkdirs()
            files.apkPart(version).writeBytes(apkBytes.copyOf(1000))
            files.apk(AppVersion(1, 2, 0)).writeBytes(apkBytes)
            assertNull(downloads.stored(installed))
            downloads.cleanUp(installed)
            assertFalse(files.apkPart(version).exists())
            // An APK without its description is never offered either; it is kept until a check replaces it.
            assertEquals(listOf("setsmith-1.2.0.apk"), names())
        }

    @Test
    fun `clean-up removes installed releases, other releases and unknown files`() =
        runBlocking {
            serve()
            downloads.download(update(AppVersion(1, 1, 0))) {}
            downloads.download(update(AppVersion(1, 2, 0))) {}
            File(dir, "something-else.bin").writeText("x")
            downloads.cleanUp(installed, keep = AppVersion(1, 2, 0))
            assertEquals(listOf("setsmith-1.2.0.apk", "setsmith-1.2.0.json"), names())
            // After the update to 1.2.0 is installed, its download goes too.
            downloads.cleanUp(AppVersion(1, 2, 0).versionCode)
            assertEquals(emptyList<String>(), names())
        }

    @Test
    fun `a description that cannot be read is not offered`() =
        runBlocking {
            dir.mkdirs()
            files.apk(version).writeBytes(apkBytes)
            files.info(version).writeText("{broken")
            assertNull(downloads.stored(installed))
            files.info(version).writeText(StoredInfo.write(StoredUpdate(update(AppVersion(1, 3, 0)), sha)))
            assertNull(downloads.stored(installed))
        }

    @Test
    fun `delete removes every file of a version`() =
        runBlocking {
            serve()
            downloads.download(update()) {}
            files.apkPart(version).writeText("x")
            downloads.delete(version)
            assertEquals(emptyList<String>(), names())
        }
}
