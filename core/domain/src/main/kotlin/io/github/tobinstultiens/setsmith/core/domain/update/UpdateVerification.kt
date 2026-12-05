package io.github.tobinstultiens.setsmith.core.domain.update

/**
 * What the system's package parser reads from a downloaded APK.
 *
 * @property signers the SHA-256 (hex) of each certificate that signs the APK now (its current signers, not the
 *   certificates of its rotation history).
 */
data class ApkFacts(
    val packageName: String,
    val versionCode: Long,
    val signers: Set<String>,
)

/** The same facts of the installed app, which the APK must match. */
data class InstalledFacts(
    val packageName: String,
    val versionCode: Long,
    val signers: Set<String>,
)

/** Why a downloaded APK is not offered for install. Each check has its own reason, in the order they are made. */
enum class VerificationFailure {
    /** The file's SHA-256 differs from the release's checksum file. */
    CHECKSUM_MISMATCH,

    /** The file is not an APK the system can read. */
    NOT_AN_APK,

    /** The APK is another app. */
    WRONG_PACKAGE,

    /** The APK's own version code is not higher than the installed one: a downgrade or the same version. */
    NOT_NEWER,

    /** The APK is not signed by exactly the certificates the installed app is signed with now. */
    SIGNATURE_MISMATCH,
}

/**
 * The verification of a downloaded update (UPD-01), in this order, each with its own [VerificationFailure]:
 * 1. the SHA-256 of the file equals the one the release states;
 * 2. the system can read it as an APK and its package name is the app's own;
 * 3. its version code is higher than the installed one (the release's tag is never trusted for this);
 * 4. its current signing certificates are exactly the installed app's current ones. A non-empty set is required on
 *    both sides; a key rotation (a new certificate with the old one only in its history) is refused, which is the
 *    conservative choice: the release key never changes (README, Releases).
 *
 * Returns null when every check passes.
 */
object UpdateVerification {
    fun decide(
        actualSha256: String,
        expectedSha256: String,
        apk: ApkFacts?,
        installed: InstalledFacts,
    ): VerificationFailure? =
        when {
            !actualSha256.equals(expectedSha256, ignoreCase = true) -> VerificationFailure.CHECKSUM_MISMATCH
            apk == null -> VerificationFailure.NOT_AN_APK
            apk.packageName != installed.packageName -> VerificationFailure.WRONG_PACKAGE
            apk.versionCode <= installed.versionCode -> VerificationFailure.NOT_NEWER
            apk.signers.isEmpty() || apk.signers != installed.signers -> VerificationFailure.SIGNATURE_MISMATCH
            else -> null
        }
}
