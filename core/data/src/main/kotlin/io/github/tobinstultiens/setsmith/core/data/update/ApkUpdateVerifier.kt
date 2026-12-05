package io.github.tobinstultiens.setsmith.core.data.update

import io.github.tobinstultiens.setsmith.core.domain.update.ApkFacts
import io.github.tobinstultiens.setsmith.core.domain.update.InstalledFacts
import io.github.tobinstultiens.setsmith.core.domain.update.StoredUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateVerification
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateVerifier
import io.github.tobinstultiens.setsmith.core.domain.update.VerificationFailure
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** What the system's package manager reads from an APK file and from the installed app. */
internal interface ApkInspector {
    /** The package name, version code and current signers of [apk]; null if the system cannot read it. */
    fun inspect(apk: File): ApkFacts?

    /** The same of the installed app. */
    fun installed(): InstalledFacts
}

/** SHA-256 of a file as 64 lower-case hex digits, or null if it cannot be read. */
internal fun sha256Of(file: File): String? =
    try {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        digest.digest().toHex()
    } catch (_: IOException) {
        null
    }

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

/**
 * Verifies a downloaded update before it is offered (UPD-01): reads the file's SHA-256 and, through [inspector], what
 * the system's package parser says about it and about the installed app; [UpdateVerification] decides, so the order
 * of the checks and their reasons are the domain's. A file that cannot be read fails the checksum.
 */
internal class ApkUpdateVerifier(
    private val files: UpdateFiles,
    private val inspector: ApkInspector,
    private val ioDispatcher: CoroutineDispatcher,
) : UpdateVerifier {
    override suspend fun verify(stored: StoredUpdate): VerificationFailure? =
        withContext(ioDispatcher) {
            val apk = files.apk(stored.update.version)
            val actual = sha256Of(apk) ?: return@withContext VerificationFailure.CHECKSUM_MISMATCH
            // The package parser only runs on a file whose checksum is right.
            if (actual != stored.expectedSha256) return@withContext VerificationFailure.CHECKSUM_MISMATCH
            UpdateVerification.decide(actual, stored.expectedSha256, inspector.inspect(apk), inspector.installed())
        }
}
