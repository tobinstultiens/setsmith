package io.github.tobinstultiens.setsmith.buildlogic

/**
 * The version name and code of a release build (REL-01), derived from a git tag `vMAJOR.MINOR.PATCH`.
 *
 * - Tag `v1.2.3` gives the name `1.2.3` and the code `1 * 1 000 000 + 2 * 1 000 + 3 = 1002003`, so every later
 *   version has a higher code, as Android requires for an update. MINOR and PATCH are 0 to 999, MAJOR 0 to 2099
 *   (Android's largest version code is 2 100 000 000), written without leading zeros; `v0.0.0` has no valid code.
 * - Anything else (`v1.2`, `v1.2.3-rc1`, `1.2.3`, `v01.2.3`) is not a release tag and fails the release build.
 * - Without a tag the build is a development version, [DEVELOPMENT_NAME] with code 1.
 */
data class ReleaseVersion(
    val name: String,
    val code: Int,
) {
    companion object {
        const val MAX_MAJOR = 2099
        const val MAX_MINOR = 999
        const val MAX_PATCH = 999
        private const val MAJOR_FACTOR = 1_000_000
        private const val MINOR_FACTOR = 1_000

        const val DEVELOPMENT_NAME = "0.0.0-dev"

        /** The version of a build that has no release tag at all. */
        val DEVELOPMENT = ReleaseVersion(DEVELOPMENT_NAME, 1)

        private val TAG = Regex("""v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)""")

        // What `git describe --tags --match "v*" --always --dirty` prints: the tag, or a commit hash when no tag
        // is reachable; then, when the commit is not the tagged one, "-<commits since the tag>-g<hash>"; then
        // "-dirty" when there are uncommitted changes.
        private val DESCRIBE =
            Regex("""(?<reference>.+?)""" + """(?:-(?<commits>[0-9]+)-g(?<hash>[0-9a-f]+))?(?<dirty>-dirty)?""")

        /**
         * The version of the release tag [tag], for example `v1.2.3`.
         *
         * @throws IllegalArgumentException when [tag] is not a release tag, with a message that says why.
         */
        fun fromTag(tag: String): ReleaseVersion {
            val numbers =
                TAG
                    .matchEntire(tag)
                    ?.groupValues
                    ?.drop(1)
                    ?.map { it.toIntOrNull() }
            require(numbers != null && numbers.none { it == null }) { invalidTag(tag) }
            val (major, minor, patch) = numbers.requireNoNulls()
            require(major <= MAX_MAJOR && minor <= MAX_MINOR && patch <= MAX_PATCH) { invalidTag(tag) }
            val code = major * MAJOR_FACTOR + minor * MINOR_FACTOR + patch
            require(code > 0) { invalidTag(tag) }
            return ReleaseVersion("$major.$minor.$patch", code)
        }

        /**
         * The version of a local build, from the output of `git describe --tags --match "v*" --always --dirty`, or
         * null when git could not tell (no git, not a repository).
         *
         * - On the tagged commit with no changes: the tag's version.
         * - After the tag or with uncommitted changes: the tag's code, and a name marked as a development build, for
         *   example `1.2.3-dev.4-gabc1234-dirty`.
         * - No tag: [DEVELOPMENT], with the commit in the name when git knows it.
         *
         * @throws IllegalArgumentException when the nearest tag starting with "v" is not a release tag.
         */
        fun fromDescribe(describe: String?): ReleaseVersion {
            val text = describe?.trim().orEmpty()
            val match = DESCRIBE.matchEntire(text) ?: return DEVELOPMENT
            val reference = match.groups["reference"]!!.value
            val dirty = match.groups["dirty"]?.value.orEmpty()
            val commits = match.groups["commits"]?.let { ".${it.value}-g${match.groups["hash"]!!.value}" }.orEmpty()
            val suffix = commits + dirty
            return when {
                // Only a commit hash: no release tag is reachable.
                !reference.startsWith("v") -> ReleaseVersion("$DEVELOPMENT_NAME-g$reference$dirty", 1)

                suffix.isEmpty() -> fromTag(reference)

                else -> fromTag(reference).let { it.copy(name = "${it.name}-dev$suffix") }
            }
        }

        private fun invalidTag(tag: String): String =
            "'$tag' is not a release tag. A release tag is vMAJOR.MINOR.PATCH, for example v1.2.3: three " +
                "numbers without leading zeros, MINOR and PATCH from 0 to $MAX_MINOR, MAJOR from 0 to $MAX_MAJOR, " +
                "not v0.0.0, and nothing after the patch number. The version code is " +
                "MAJOR * $MAJOR_FACTOR + MINOR * $MINOR_FACTOR + PATCH."
    }
}
