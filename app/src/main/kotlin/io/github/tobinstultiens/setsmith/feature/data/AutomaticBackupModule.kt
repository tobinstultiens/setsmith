package io.github.tobinstultiens.setsmith.feature.data

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import dagger.Binds
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.usecase.RunAutomaticBackupUseCase
import javax.inject.Inject
import javax.inject.Provider

/** Automatic backup (DAT-02): the WorkManager scheduler behind the domain interface. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AutomaticBackupModule {
    @Binds
    abstract fun bindScheduler(scheduler: WorkManagerBackupScheduler): AutomaticBackupScheduler
}

/**
 * Creates the app's workers with their dependencies. The dependencies are [Provider]s, resolved only when WorkManager
 * creates a worker, so the factory itself opens nothing.
 */
class SetsmithWorkerFactory
    @Inject
    constructor(
        private val runBackup: Provider<RunAutomaticBackupUseCase>,
        private val notifier: Provider<BackupNotifier>,
    ) : WorkerFactory() {
        override fun createWorker(
            appContext: Context,
            workerClassName: String,
            workerParameters: WorkerParameters,
        ): ListenableWorker? =
            when (workerClassName) {
                AutomaticBackupWorker::class.java.name -> {
                    AutomaticBackupWorker(appContext, workerParameters, runBackup.get(), notifier.get())
                }

                // Not ours (for example a worker of a library): WorkManager's default factory creates it.
                else -> {
                    null
                }
            }
    }

/** Lets the `Application` fetch the worker factory when WorkManager first asks for it, instead of injecting it. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerFactoryEntryPoint {
    fun workerFactory(): SetsmithWorkerFactory
}
