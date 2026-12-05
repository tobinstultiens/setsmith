package io.github.tobinstultiens.setsmith.core.data.update

import java.net.URL

/**
 * Which URLs the updater may open (UPD-01): HTTPS on the default port to a host of [allowedHosts], nothing else; no
 * user name or password in the URL. Every request and every redirect is checked before it is opened.
 *
 * [allowLoopbackHttp] lets a debug build's test endpoint on this device (`localhost`, `127.0.0.1`, any port) use
 * plain HTTP; only the debug source set ever sets it, and the release variant has no code that does
 * (`BuildEndpoint` in `src/release`).
 */
internal data class UrlPolicy(
    val allowedHosts: Set<String>,
    val allowLoopbackHttp: Boolean = false,
) {
    fun allows(url: URL): Boolean {
        val host = url.host.lowercase()
        if (url.userInfo != null || host !in allowedHosts) return false
        return when (url.protocol) {
            "https" -> url.port == -1 || url.port == HTTPS_PORT || (allowLoopbackHttp && host in LOOPBACK)
            "http" -> allowLoopbackHttp && host in LOOPBACK
            else -> false
        }
    }

    companion object {
        private const val HTTPS_PORT = 443
        val LOOPBACK = setOf("localhost", "127.0.0.1")

        /**
         * GitHub's own hosts: the API, the release download page, and the two hosts GitHub serves release files from
         * (a download from `github.com` redirects to `release-assets.githubusercontent.com` today, to
         * `objects.githubusercontent.com` before mid-2025). All four belong to GitHub.
         */
        val GITHUB =
            UrlPolicy(
                setOf(
                    "api.github.com",
                    "github.com",
                    "release-assets.githubusercontent.com",
                    "objects.githubusercontent.com",
                ),
            )
    }
}

/** Where the latest release is asked for, and which URLs may be opened on the way. */
internal data class UpdateEndpoint(
    val latestReleaseUrl: String,
    val policy: UrlPolicy,
) {
    companion object {
        /** This repository's releases. A build constant, never user input. */
        const val GITHUB_LATEST_RELEASE = "https://api.github.com/repos/tobinstultiens/setsmith/releases/latest"

        val GitHub = UpdateEndpoint(GITHUB_LATEST_RELEASE, UrlPolicy.GITHUB)
    }
}
