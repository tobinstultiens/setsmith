package io.github.tobinstultiens.setsmith.core.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateVerificationTest {
    private val sha = "ab".repeat(32)
    private val installed = InstalledFacts("io.github.tobinstultiens.setsmith", 1_000_000, setOf("cert-a"))
    private val good = ApkFacts("io.github.tobinstultiens.setsmith", 1_001_000, setOf("cert-a"))

    private fun decide(
        apk: ApkFacts? = good,
        actual: String = sha,
    ) = UpdateVerification.decide(actual, sha, apk, installed)

    @Test
    fun `a matching APK passes`() {
        assertNull(decide())
        assertNull(decide(actual = sha.uppercase()))
    }

    @Test
    fun `a different checksum fails first, whatever the APK`() {
        assertEquals(VerificationFailure.CHECKSUM_MISMATCH, decide(actual = "cd".repeat(32)))
        assertEquals(VerificationFailure.CHECKSUM_MISMATCH, decide(apk = null, actual = ""))
    }

    @Test
    fun `a file the system cannot read is not an APK`() {
        assertEquals(VerificationFailure.NOT_AN_APK, decide(apk = null))
    }

    @Test
    fun `another package fails`() {
        assertEquals(VerificationFailure.WRONG_PACKAGE, decide(good.copy(packageName = "io.github.evil")))
    }

    @Test
    fun `the same or a lower version code fails, whatever the release said`() {
        assertEquals(VerificationFailure.NOT_NEWER, decide(good.copy(versionCode = 1_000_000)))
        assertEquals(VerificationFailure.NOT_NEWER, decide(good.copy(versionCode = 999_999)))
    }

    @Test
    fun `other, extra, missing or rotated signers fail`() {
        assertEquals(VerificationFailure.SIGNATURE_MISMATCH, decide(good.copy(signers = setOf("cert-b"))))
        assertEquals(VerificationFailure.SIGNATURE_MISMATCH, decide(good.copy(signers = setOf("cert-a", "cert-b"))))
        assertEquals(VerificationFailure.SIGNATURE_MISMATCH, decide(good.copy(signers = emptySet())))
        assertEquals(
            VerificationFailure.SIGNATURE_MISMATCH,
            UpdateVerification.decide(sha, sha, good.copy(signers = emptySet()), installed.copy(signers = emptySet())),
        )
    }
}
