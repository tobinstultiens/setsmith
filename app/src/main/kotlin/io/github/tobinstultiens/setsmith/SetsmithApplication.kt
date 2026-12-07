package io.github.tobinstultiens.setsmith

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.work.Configuration
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import io.github.tobinstultiens.setsmith.feature.data.WorkerFactoryEntryPoint

/**
 * The application. It must do nothing when it is created: Android also creates it in the `:restart` process of
 * `RestartActivity` (DAT-01), which may run while the old main process is still alive. So it injects nothing and
 * starts nothing; the database and the settings refuse to open in that process (`AppProcess` in `:core:data`).
 *
 * WorkManager (automatic backup, DAT-02) is initialised on demand, not by its startup provider (removed in the
 * manifest): the first `WorkManager.getInstance` call asks [workManagerConfiguration], and only then is the worker
 * factory fetched from Hilt. Only the main process ever makes that call, and [Configuration.Builder.setDefaultProcessName]
 * keeps WorkManager from scheduling or running work in any other process. In a release build WorkManager logs
 * only warnings and errors ([workManagerLogLevel], issue 93); a debug build keeps its normal logging.
 */
@HiltAndroidApp
class SetsmithApplication :
    Application(),
    Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() {
            val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
            val entryPoint = EntryPointAccessors.fromApplication(this, WorkerFactoryEntryPoint::class.java)
            return Configuration
                .Builder()
                .setDefaultProcessName(packageName)
                .setMinimumLoggingLevel(workManagerLogLevel(debuggable))
                .setWorkerFactory(entryPoint.workerFactory())
                .build()
        }
}

/**
 * The minimum level WorkManager logs at: WorkManager's own default (info) in a debuggable (debug) build, warnings and errors only in a
 * release build, so the library writes no `WM-*` debug or info lines there.
 */
internal fun workManagerLogLevel(debuggable: Boolean): Int = if (debuggable) Log.INFO else Log.WARN
