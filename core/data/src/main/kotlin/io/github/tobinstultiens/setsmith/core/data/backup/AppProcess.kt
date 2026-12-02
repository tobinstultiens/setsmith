package io.github.tobinstultiens.setsmith.core.data.backup

import android.app.Application
import android.os.Build
import java.io.File

/**
 * Keeps the app's data out of its helper processes.
 *
 * `RestartActivity` (DAT-01, in `:app`) runs in the process `<package>:restart` while the old main process may still
 * be alive. Android creates the `Application`, with its Hilt component, in that process too. If anything there
 * opened the database or a DataStore, or ran the restore installer, two processes would hold the same files and a
 * pending restore could be installed under a live database. Every provider of stored data therefore calls
 * [requireDataProcess] first, so such a mistake fails at once and loudly instead of corrupting data quietly.
 */
internal object AppProcess {
    /** The suffix of the restart process's name, as declared for `RestartActivity` in the app's manifest. */
    const val RESTART_PROCESS_SUFFIX = ":restart"

    /** Throws if [processName] is the restart process; nothing in it may open stored data. */
    fun requireDataProcess(processName: String? = currentName()) {
        check(processName == null || !processName.endsWith(RESTART_PROCESS_SUFFIX)) {
            "Stored data must not be opened in the process $processName"
        }
    }

    /** The name of this process, or null if it cannot be read. */
    fun currentName(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            runCatching {
                File("/proc/self/cmdline")
                    .readText()
                    .substringBefore('\u0000')
                    .trim()
                    .ifEmpty { null }
            }.getOrNull()
        }
}
