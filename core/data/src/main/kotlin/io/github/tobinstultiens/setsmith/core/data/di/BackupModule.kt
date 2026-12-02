package io.github.tobinstultiens.setsmith.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.backup.BackupLocations
import io.github.tobinstultiens.setsmith.core.data.backup.ContentResolverDocuments
import io.github.tobinstultiens.setsmith.core.data.backup.FileBackupRepository
import io.github.tobinstultiens.setsmith.core.data.backup.ManifestFactory
import io.github.tobinstultiens.setsmith.core.data.backup.RestoreInstaller
import io.github.tobinstultiens.setsmith.core.data.backup.RestoreStager
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.applySetsmithConfiguration
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupRepository
import kotlinx.coroutines.CoroutineDispatcher
import java.time.Clock
import javax.inject.Singleton

/** Backup and restore (DAT-01): the file-based repository and the installer of committed restores. */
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
    fun provideBackupRepository(
        @ApplicationContext context: Context,
        database: SetsmithDatabase,
        settings: DataStore<Preferences>,
        locations: BackupLocations,
        clock: Clock,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): BackupRepository {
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
}
