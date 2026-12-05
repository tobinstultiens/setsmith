package io.github.tobinstultiens.setsmith.core.domain.update

/**
 * What GitHub says about the latest release of this repository (UPD-01). Only what the updater reads is kept;
 * nothing of it is trusted for the install decision, which the downloaded APK's own version code makes.
 *
 * @property notes the release's description as plain text, unchanged (shortened only for display).
 */
data class ReleaseInfo(
    val tagName: String,
    val draft: Boolean,
    val prerelease: Boolean,
    val notes: String,
    val assets: List<ReleaseAsset>,
)

/** One file attached to a release: its name, its size in bytes as GitHub states it and where to download it. */
data class ReleaseAsset(
    val name: String,
    val sizeBytes: Long,
    val downloadUrl: String,
)

/**
 * A release that is newer than the installed app and has both files the updater needs.
 *
 * @property notes the release notes, already shortened for display ([UpdateRules.shortenNotes]).
 * @property apk `setsmith-<version>.apk`.
 * @property checksum `setsmith-<version>.apk.sha256`.
 */
data class AvailableUpdate(
    val version: AppVersion,
    val notes: String,
    val apk: ReleaseAsset,
    val checksum: ReleaseAsset,
)

/**
 * A completely downloaded update: the APK lies in the app's private cache under a name the data layer derives from
 * [update]'s version, with [expectedSha256] taken from the release's checksum file (64 lower-case hex digits).
 */
data class StoredUpdate(
    val update: AvailableUpdate,
    val expectedSha256: String,
)

/** What [UpdateRules.evaluate] makes of the latest release. */
sealed interface ReleaseDecision {
    /** A newer release with both files: download and verify it. */
    data class Newer(
        val update: AvailableUpdate,
    ) : ReleaseDecision

    /** The release is not newer than the installed app (or is a draft or pre-release): nothing to do. */
    data object NotNewer : ReleaseDecision

    /** The answer cannot be used: a malformed tag, a file missing, or an APK larger than the limit. */
    data class Unusable(
        val reason: Reason,
    ) : ReleaseDecision

    enum class Reason { MALFORMED_TAG, MISSING_ASSET, TOO_LARGE }
}
