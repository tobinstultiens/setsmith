package io.github.tobinstultiens.setsmith.core.domain.update

/**
 * A release version MAJOR.MINOR.PATCH (UPD-01), with the same limits as the release build (`build-logic`,
 * `ReleaseVersion.kt`): MINOR and PATCH 0 to 999, MAJOR 0 to 2099, no leading zeros. Its [versionCode] is the one
 * the release build gives an APK of this version, so a higher version always has a higher code.
 */
data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<AppVersion> {
    init {
        require(major in 0..MAX_MAJOR && minor in 0..MAX_PART && patch in 0..MAX_PART) { "Not a release version" }
    }

    /** `major * 1 000 000 + minor * 1 000 + patch`, as the release build computes it. */
    val versionCode: Long get() = major * MAJOR_FACTOR + minor * MINOR_FACTOR + patch

    override fun compareTo(other: AppVersion): Int = versionCode.compareTo(other.versionCode)

    /** `1.2.3`, as in the asset names and the version name. */
    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        const val MAX_MAJOR = 2099
        const val MAX_PART = 999
        private const val MAJOR_FACTOR = 1_000_000L
        private const val MINOR_FACTOR = 1_000L
        private val TAG = Regex("""^v(0|[1-9]\d{0,3})\.(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})$""")

        /**
         * The version of a release tag `vMAJOR.MINOR.PATCH`, or null for anything else: no `v`, missing or extra
         * parts, leading zeros, a suffix (`v1.2.3-rc1`), white space, or a part above its limit.
         */
        fun parseTag(tag: String): AppVersion? {
            val match = TAG.matchEntire(tag) ?: return null
            val (major, minor, patch) = match.destructured.toList().map(String::toInt)
            return if (major <= MAX_MAJOR) AppVersion(major, minor, patch) else null
        }

        /**
         * The version a release build's [code] stands for, or null for a code no release has (zero, negative, or
         * above the largest release code). A debug build's code 1 is version 0.0.1, lower than every real release.
         */
        fun fromVersionCode(code: Long): AppVersion? {
            if (code < 1 || code > AppVersion(MAX_MAJOR, MAX_PART, MAX_PART).versionCode) return null
            return AppVersion(
                major = (code / MAJOR_FACTOR).toInt(),
                minor = ((code % MAJOR_FACTOR) / MINOR_FACTOR).toInt(),
                patch = (code % MINOR_FACTOR).toInt(),
            )
        }
    }
}
