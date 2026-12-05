package io.github.tobinstultiens.setsmith.core.data.update

import android.content.Context

/**
 * The release build's update endpoint: always this repository's GitHub releases. The release source set has no
 * override of any kind (the debug one is in `src/debug`); `BuildEndpointReleaseTest` checks it.
 */
internal object BuildEndpoint {
    /** Whether this variant can point the updater anywhere else. */
    const val HAS_OVERRIDE = false

    @Suppress("UNUSED_PARAMETER", "UnusedParameter")
    fun resolve(context: Context): UpdateEndpoint? = UpdateEndpoint.GitHub
}
