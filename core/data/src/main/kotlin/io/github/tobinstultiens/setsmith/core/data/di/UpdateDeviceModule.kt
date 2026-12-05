package io.github.tobinstultiens.setsmith.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.log.DataLog
import io.github.tobinstultiens.setsmith.core.data.update.ApkUpdateVerifier
import io.github.tobinstultiens.setsmith.core.data.update.ConnectivityNetworkMonitor
import io.github.tobinstultiens.setsmith.core.data.update.DataStoreUpdatePreferences
import io.github.tobinstultiens.setsmith.core.data.update.InstallResults
import io.github.tobinstultiens.setsmith.core.data.update.PackageInstallerSessions
import io.github.tobinstultiens.setsmith.core.data.update.PackageInstallerUpdateInstaller
import io.github.tobinstultiens.setsmith.core.data.update.PackageManagerApkInspector
import io.github.tobinstultiens.setsmith.core.data.update.UpdateFiles
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.update.NetworkMonitor
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateInstaller
import io.github.tobinstultiens.setsmith.core.domain.update.UpdatePreferences
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateScope
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateVerifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/** The device side of the in-app update (UPD-01): verify and install, the network type, the settings, the scope. */
@Module
@InstallIn(SingletonComponent::class)
internal object UpdateDeviceModule {
    @Provides
    @Singleton
    fun provideVerifier(
        @ApplicationContext context: Context,
        files: UpdateFiles,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): UpdateVerifier = ApkUpdateVerifier(files, PackageManagerApkInspector(context), ioDispatcher)

    @Provides
    @Singleton
    fun provideInstallResults(): InstallResults = InstallResults()

    @Provides
    @Singleton
    fun provideInstaller(
        @ApplicationContext context: Context,
        files: UpdateFiles,
        results: InstallResults,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): UpdateInstaller =
        PackageInstallerUpdateInstaller(context, files, results, PackageInstallerSessions(context), ioDispatcher)

    @Provides
    fun provideNetworkMonitor(
        @ApplicationContext context: Context,
    ): NetworkMonitor = ConnectivityNetworkMonitor(context)

    /** The settings DataStore, so the switch and the time of the last check are backed up with the settings. */
    @Provides
    @Singleton
    fun providePreferences(dataStore: DataStore<Preferences>): UpdatePreferences = DataStoreUpdatePreferences(dataStore)

    /**
     * Lives as long as the process; each step runs as a child job, cancelled with it. The update handles every
     * failure of its steps itself; anything that still escapes is logged here and never crashes the app.
     */
    @Provides
    @Singleton
    @UpdateScope
    fun provideScope(
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): CoroutineScope =
        CoroutineScope(
            SupervisorJob() + ioDispatcher +
                CoroutineExceptionHandler { _, failure -> DataLog.warn("Update", "An update step failed", failure) },
        )
}
