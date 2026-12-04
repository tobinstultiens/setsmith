package io.github.tobinstultiens.setsmith.core.data.log

import android.util.Log

/**
 * The only way code in this module writes to logcat: a warning about a failure that is handled (a backup step, a
 * restore, scheduling the automatic backup), for development. A release build has no logging of its own (REL-01):
 * R8 removes every call of [warn], with the message it builds (`src/main/keepRules/logging.keep`), so neither the
 * tags nor the messages are in the release APK. Logging that should stay out of release goes through here, not
 * through `android.util.Log`.
 */
internal object DataLog {
    fun warn(
        tag: String,
        message: String,
        failure: Throwable,
    ) {
        Log.w(tag, message, failure)
    }
}
