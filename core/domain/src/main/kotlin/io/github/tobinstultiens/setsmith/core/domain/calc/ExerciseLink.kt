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
 * refused. An empty field means no link. An accepted link is stored by [normalize]: trimmed, with the scheme and the
 * host in lower case (Android matches both case-sensitively when it looks for an app to open the link) and everything
 * else as typed. The app never fetches it, it only hands it to the system to open.
 */
object ExerciseLink {
    private val webSchemes = setOf("http", "https")
    private val portSuffix = Regex(":[0-9]*$")
    private const val SCHEME_SEPARATOR = "://"

    /**
     * [raw] as it is stored and opened: without surrounding whitespace and, when it is an accepted link, with the
     * scheme and the host in lower case. User info, port, path, query and fragment stay exactly as typed, since they
     * may be case-sensitive. A refused text is only trimmed. Empty means no link.
     */
    fun normalize(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty() || error(text) != null) return text
        // An accepted link is hierarchical with an authority, so it reads "<scheme>://<raw authority><rest>".
        val scheme = text.substringBefore(':')
        val authority = checkNotNull(URI(text).rawAuthority)
        val rest = text.substring(scheme.length + SCHEME_SEPARATOR.length + authority.length)
        val userInfo = if ('@' in authority) authority.substringBeforeLast('@') + "@" else ""
        val hostAndPort = authority.substringAfterLast('@')
        return scheme.lowercase(Locale.ROOT) + SCHEME_SEPARATOR + userInfo + hostAndPort.lowercase(Locale.ROOT) + rest
    }

    /** What is wrong with [raw], or null when it is accepted (an empty or blank text is accepted as "no link"). */
    fun error(raw: String): LinkError? {
        val text = raw.trim()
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
     * Whether the stored link [raw] may be handed to the system to open: it is a link (not empty) and this rule
     * accepts it. Checked again when a link is shown and opened, because a link can reach the database without
     * passing the field (a restored backup file made by hand), and nothing else may be started: not `javascript:`,
     * `intent:`, `content:` or `file:`.
     */
    fun canOpen(raw: String): Boolean = raw.isNotBlank() && isValid(raw)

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
