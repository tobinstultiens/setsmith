package io.github.tobinstultiens.setsmith.core.data.update

import io.github.tobinstultiens.setsmith.core.domain.update.ApkFacts
import io.github.tobinstultiens.setsmith.core.domain.update.AppVersion
import io.github.tobinstultiens.setsmith.core.domain.update.InstalledFacts
import io.github.tobinstultiens.setsmith.core.domain.update.StoredUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFixtures
import io.github.tobinstultiens.setsmith.core.domain.update.VerificationFailure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

/** The verifier's decisions with a fake package parser: each check fails on its own (UPD-01). */
class ApkUpdateVerifierTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class FakeInspector(
        var apk: ApkFacts?,
        var app: InstalledFacts,
    ) : ApkInspector {
        val inspected = mutableListOf<File>()

        override fun inspect(apk: File): ApkFacts? = this.apk.also { inspected += apk }

        override fun installed(): InstalledFacts = app
    }

    private val update = UpdateFixtures.update(AppVersion(1, 1, 0))
    private val bytes = "an apk".encodeToByteArray()
    private val sha = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
    private val app = InstalledFacts("io.github.tobinstultiens.setsmith", 1_000_000, setOf("release-cert"))
    private val inspector =
        FakeInspector(ApkFacts("io.github.tobinstultiens.setsmith", 1_001_000, setOf("release-cert")), app)

    private fun verify(expected: String = sha): VerificationFailure? =
        runBlocking {
            val files = UpdateFiles(folder.root)
            files.apk(update.version).writeBytes(bytes)
            ApkUpdateVerifier(files, inspector, Dispatchers.IO).verify(StoredUpdate(update, expected))
        }

    @Test
    fun `a file with the right checksum, package, version and signer passes`() {
        assertNull(verify())
    }

    @Test
    fun `a wrong checksum fails before the file is parsed`() {
        assertEquals(VerificationFailure.CHECKSUM_MISMATCH, verify(expected = "00".repeat(32)))
        assertEquals(emptyList<File>(), inspector.inspected)
    }

    @Test
    fun `a missing file fails the checksum`() {
        val files = UpdateFiles(folder.root.resolve("empty"))
        val result =
            runBlocking { ApkUpdateVerifier(files, inspector, Dispatchers.IO).verify(StoredUpdate(update, sha)) }
        assertEquals(VerificationFailure.CHECKSUM_MISMATCH, result)
    }

    @Test
    fun `a file the system cannot parse is refused`() {
        inspector.apk = null
        assertEquals(VerificationFailure.NOT_AN_APK, verify())
    }

    @Test
    fun `another package is refused`() {
        inspector.apk = inspector.apk!!.copy(packageName = "com.example.lookalike")
        assertEquals(VerificationFailure.WRONG_PACKAGE, verify())
    }

    @Test
    fun `a version code that is not higher is refused`() {
        inspector.apk = inspector.apk!!.copy(versionCode = 1_000_000)
        assertEquals(VerificationFailure.NOT_NEWER, verify())
        inspector.apk = inspector.apk!!.copy(versionCode = 1)
        assertEquals(VerificationFailure.NOT_NEWER, verify())
    }

    @Test
    fun `another signer is refused`() {
        inspector.apk = inspector.apk!!.copy(signers = setOf("throwaway-cert"))
        assertEquals(VerificationFailure.SIGNATURE_MISMATCH, verify())
    }
}
