package io.github.tobinstultiens.setsmith.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.backup.AUTOMATIC_BACKUP_STORE_FILE
import io.github.tobinstultiens.setsmith.core.data.backup.AppProcess
import io.github.tobinstultiens.setsmith.core.data.backup.BackupLocations
import io.github.tobinstultiens.setsmith.core.data.backup.ContentResolverDocumentTree
import io.github.tobinstultiens.setsmith.core.data.backup.ContentResolverDocuments
import io.github.tobinstultiens.setsmith.core.data.backup.DataStoreAutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.data.backup.DocumentTreeBackupFolders
import io.github.tobinstultiens.setsmith.core.data.backup.FileBackupRepository
import io.github.tobinstultiens.setsmith.core.data.backup.ManifestFactory
import io.github.tobinstultiens.setsmith.core.data.backup.RestoreInstaller
import io.github.tobinstultiens.setsmith.core.data.backup.RestoreStager
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.applySetsmithConfiguration
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.repository.AutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupFolderRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupRepository
import kotlinx.coroutines.CoroutineDispatcher
import java.io.File
import java.time.Clock
import javax.inject.Singleton

/**
 * Backup and restore (DAT-01): the file-based repository and the installer of committed restores. Automatic backup
 * (DAT-02): its state and the backup folder; the scheduler is bound in `:app`.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object BackupModule {
    @Provides
    @Singleton
    fun provideBackupLocations(
        @ApplicationContext context: Context,
    ): BackupLocations = BackupLocations.of(context)

    @Provides
    @Singleton
    fun provideRestoreInstaller(locations: BackupLocations): RestoreInstaller = RestoreInstaller(locations)

    @Provides
    @Singleton
    fun provideFileBackupRepository(
        @ApplicationContext context: Context,
        database: SetsmithDatabase,
        settings: DataStore<Preferences>,
        locations: BackupLocations,
        clock: Clock,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): FileBackupRepository {
        val driver = BundledSQLiteDriver()
        val documents = ContentResolverDocuments(context)
        return FileBackupRepository(
            database = database,
            settings = settings,
            locations = locations,
            documents = documents,
            stager =
                RestoreStager(
                    locations = locations,
                    documents = documents,
                    driver = driver,
                    // The app's own configuration: its migrations, no destructive fallback.
                    openDatabase = { file ->
                        Room
                            .databaseBuilder(context, SetsmithDatabase::class.java, file.absolutePath)
                            .applySetsmithConfiguration(driver)
                            .build()
                    },
                    ioDispatcher = ioDispatcher,
                ),
            manifests =
                ManifestFactory(
                    appVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown",
                    clock = clock,
                ),
            ioDispatcher = ioDispatcher,
        )
    }

    @Provides
    fun provideBackupRepository(repository: FileBackupRepository): BackupRepository = repository

    /**
     * What automatic backup (DAT-02) remembers, in `no_backup`: it describes this installation's folder permission,
     * so it is neither in a backup file nor in Android's own backup. The only DataStore of that file.
     */
    @Provides
    @Singleton
    fun provideAutomaticBackupState(
        @ApplicationContext context: Context,
    ): AutomaticBackupStateRepository {
        AppProcess.requireDataProcess()
        return DataStoreAutomaticBackupStateRepository(
            PreferenceDataStoreFactory.create(
                produceFile = { File(context.noBackupFilesDir, AUTOMATIC_BACKUP_STORE_FILE) },
            ),
        )
    }

    @Provides
    @Singleton
    fun provideBackupFolders(
        @ApplicationContext context: Context,
        backups: FileBackupRepository,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): BackupFolderRepository = DocumentTreeBackupFolders(ContentResolverDocumentTree(context), backups, ioDispatcher)
}
