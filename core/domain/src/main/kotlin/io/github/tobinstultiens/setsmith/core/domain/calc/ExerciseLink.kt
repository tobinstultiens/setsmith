package io.github.tobinstultiens.setsmith.core.domain.calc

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** Why a typed exercise link is refused. */
enum class LinkError {
    /** The address is not an `http` or `https` address (another scheme such as `javascript:`, or none at all). */
    NOT_WEB,

    /** It starts like a web address but is not a complete one: no host, spaces or characters an address cannot have. */
    MALFORMED,
}

/**
 * The rule for an exercise's link (EXR-03): after trimming, an absolute `http` or `https` address with a host.
 * Everything else (other schemes such as `javascript:`, `file:`, `content:` or `intent:`, no host, spaces inside) is
 * refused. An empty field means no link. The link is stored as typed, only trimmed; the app never fetches it, it
 * only hands it to the system to open.
 */
object ExerciseLink {
    private val webSchemes = setOf("http", "https")
    private val portSuffix = Regex(":[0-9]*$")

    /** [raw] as it is stored: without surrounding whitespace. Empty means no link. */
    fun normalize(raw: String): String = raw.trim()

    /** What is wrong with [raw], or null when it is accepted (an empty or blank text is accepted as "no link"). */
    fun error(raw: String): LinkError? {
        val text = normalize(raw)
        if (text.isEmpty()) return null
        val uri =
            try {
                URI(text)
            } catch (_: URISyntaxException) {
                null
            }
        val scheme = (uri?.scheme ?: text.substringBefore(':', "")).lowercase(Locale.ROOT)
        return when {
            scheme !in webSchemes -> LinkError.NOT_WEB
            uri == null || uri.isOpaque || text.any { it.isWhitespace() } || host(uri).isEmpty() -> LinkError.MALFORMED
            else -> null
        }
    }

    /** Whether [raw] may be stored as the link (an empty text may: it means no link). */
    fun isValid(raw: String): Boolean = error(raw) == null

    /**
     * The host of [uri] taken from its authority, without user info and port. `URI.host` is not used because it is
     * null for hosts it does not parse as ASCII host names (`bücher.de`, `my_host`), which are still addresses a
     * browser opens.
     */
    private fun host(uri: URI): String {
        val authority = uri.rawAuthority ?: return ""
        val afterUser = authority.substringAfterLast('@')
        val isIpv6 = afterUser.startsWith("[")
        return if (isIpv6) afterUser.substringBefore(']').drop(1) else afterUser.replace(portSuffix, "")
    }
}
