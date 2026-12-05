package io.github.tobinstultiens.setsmith.core.data.update

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.MalformedURLException
import java.net.URL

/**
 * The debug build's update endpoint (UPD-01). A debug build is signed with another key and could never install a
 * real release, so against GitHub it does nothing: without an override it has no endpoint and the updater stays
 * off. For testing, the file [OVERRIDE_FILE] in the app's private files may hold the URL of a test endpoint's
 * "latest release" (for example `http://localhost:8080/latest.json`, reached through `adb reverse`); it is written
 * with `adb shell run-as`, which works for debuggable builds only. Plain HTTP is allowed only to this device itself.
 *
 * This file exists only in the debug source set; the release variant's `BuildEndpoint` has no override.
 */
internal object BuildEndpoint {
    /** Whether this variant can point the updater anywhere else. */
    const val HAS_OVERRIDE = true

    const val OVERRIDE_FILE = "update_endpoint_override"

    fun resolve(context: Context): UpdateEndpoint? {
        val text =
            try {
                File(context.filesDir, OVERRIDE_FILE).takeIf { it.isFile }?.readText()?.trim()
            } catch (_: IOException) {
                null
            } ?: return null
        val url =
            try {
                URL(text)
            } catch (_: MalformedURLException) {
                return null
            }
        val policy = UrlPolicy(setOf(url.host.lowercase()), allowLoopbackHttp = true)
        return UpdateEndpoint(text, policy).takeIf { policy.allows(url) }
    }
}
