package io.github.tobinstultiens.setsmith.core.domain.update

import java.time.Duration
import java.time.Instant

/**
 * The rules of the in-app update (UPD-01): when the automatic check is due, which release counts as newer, which
 * files it must have and how large they may be, how the checksum file is read and how the notes are shortened.
 */
object UpdateRules {
    /** The automatic check runs at most once in this time; "Check now" ignores it. */
    val CHECK_INTERVAL: Duration = Duration.ofHours(24)

    /**
     * How long an install without a result may stand still before it counts as interrupted: its session is gone, or
     * its progress has not moved (a confirmation the system never showed, or that the user left open and went away).
     * Long enough for a confirmed install, which ends the process when it is done.
     */
    val INSTALL_STALL_WINDOW: Duration = Duration.ofSeconds(60)

    /** The largest APK the updater downloads; the download stops as soon as it gets past this. */
    const val MAX_APK_BYTES: Long = 100L * 1024 * 1024

    /** The largest checksum file the updater reads (one line: 64 hex digits, two spaces and the file name). */
    const val MAX_CHECKSUM_BYTES: Long = 4L * 1024

    /** The largest answer about the latest release the updater reads. */
    const val MAX_RELEASE_JSON_BYTES: Long = 1024L * 1024

    /** The release notes are shown up to this many characters. */
    const val NOTES_MAX_CHARS = 1500

    private val SHA256 = Regex("^[0-9a-fA-F]{64}$")
    private val HEADING = Regex("^#{1,6}\\s+")
    private val BULLET = Regex("^[*-]\\s+")

    /** The APK of release [version]: `setsmith-1.2.3.apk`, as the release workflow names it. */
    fun apkName(version: AppVersion): String = "setsmith-$version.apk"

    /** The checksum file of release [version]: `setsmith-1.2.3.apk.sha256`. */
    fun checksumName(version: AppVersion): String = "${apkName(version)}.sha256"

    /**
     * Whether the automatic check runs now: the switch is on and the last attempt (successful or not) was at least
     * [CHECK_INTERVAL] ago, or never. A last attempt in the future (the clock was set back) does not block the check
     * for longer than the interval from now: it counts as due once [now] is that far from it either way.
     */
    fun isCheckDue(
        autoCheck: Boolean,
        lastAttempt: Instant?,
        now: Instant,
    ): Boolean = autoCheck && (lastAttempt == null || Duration.between(lastAttempt, now).abs() >= CHECK_INTERVAL)

    /**
     * What to do with [release] when the installed app has [installedVersionCode]. A draft or pre-release is never
     * newer; nor is a tag that is not higher than the installed version. A newer release needs both of its files
     * by their exact names, and an APK of at most [MAX_APK_BYTES] as stated.
     */
    fun evaluate(
        release: ReleaseInfo,
        installedVersionCode: Long,
    ): ReleaseDecision {
        val version = AppVersion.parseTag(release.tagName)
        return when {
            release.draft || release.prerelease -> ReleaseDecision.NotNewer
            version == null -> ReleaseDecision.Unusable(ReleaseDecision.Reason.MALFORMED_TAG)
            version.versionCode <= installedVersionCode -> ReleaseDecision.NotNewer
            else -> newer(release, version)
        }
    }

    private fun newer(
        release: ReleaseInfo,
        version: AppVersion,
    ): ReleaseDecision {
        val apk = release.assets.singleOrNull { it.name == apkName(version) }
        val checksum = release.assets.singleOrNull { it.name == checksumName(version) }
        return when {
            apk == null || checksum == null -> {
                ReleaseDecision.Unusable(ReleaseDecision.Reason.MISSING_ASSET)
            }

            apk.sizeBytes > MAX_APK_BYTES || checksum.sizeBytes > MAX_CHECKSUM_BYTES -> {
                ReleaseDecision.Unusable(ReleaseDecision.Reason.TOO_LARGE)
            }

            else -> {
                ReleaseDecision.Newer(AvailableUpdate(version, shortenNotes(release.notes), apk, checksum))
            }
        }
    }

    /**
     * The SHA-256 a checksum file states: its first token (as `sha256sum` writes it, `<hex>  <file name>`), in lower
     * case, or null when that token is not 64 hex digits.
     */
    fun parseChecksum(text: String): String? =
        text
            .trim()
            .split(Regex("\\s+"))
            .firstOrNull()
            ?.takeIf { SHA256.matches(it) }
            ?.lowercase()

    /**
     * The release notes as plain text for reading in the app: control characters removed, Markdown headings and
     * bullets turned into plain lines, empty lines collapsed, and at most [maxChars] characters, cut at a word
     * with "…" after it. Links stay text; nothing of it is ever opened by itself.
     */
    fun shortenNotes(
        notes: String,
        maxChars: Int = NOTES_MAX_CHARS,
    ): String {
        val lines =
            notes
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .filter { it == '\n' || it == '\t' || !it.isISOControl() }
                .lines()
                .map { line -> line.trim().replace(HEADING, "").replace(BULLET, "• ") }
        val text =
            lines
                .fold(mutableListOf<String>()) { kept, line ->
                    if (line.isNotEmpty() || kept.lastOrNull()?.isNotEmpty() == true) kept += line
                    kept
                }.joinToString("\n")
                .trim()
        if (text.length <= maxChars) return text
        val cut = text.substring(0, maxChars)
        val atWord = cut.substring(0, cut.lastIndexOf(' ').takeIf { it > maxChars / 2 } ?: cut.length)
        return atWord.trimEnd() + "…"
    }
}
