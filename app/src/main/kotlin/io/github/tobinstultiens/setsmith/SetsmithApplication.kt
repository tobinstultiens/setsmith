package io.github.tobinstultiens.setsmith

import android.app.Application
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
 * keeps WorkManager from scheduling or running work in any other process.
 */
@HiltAndroidApp
class SetsmithApplication :
    Application(),
    Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() =
            Configuration
                .Builder()
                .setDefaultProcessName(packageName)
                .setWorkerFactory(
                    EntryPointAccessors.fromApplication(this, WorkerFactoryEntryPoint::class.java).workerFactory(),
                ).build()
}
