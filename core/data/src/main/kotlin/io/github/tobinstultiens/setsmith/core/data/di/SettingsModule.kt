package io.github.tobinstultiens.setsmith.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.backup.AppProcess
import io.github.tobinstultiens.setsmith.core.data.backup.RestoreInstaller
import io.github.tobinstultiens.setsmith.core.data.settings.AndroidDeviceWeekStart
import io.github.tobinstultiens.setsmith.core.data.settings.DataStoreSettingsRepository
import io.github.tobinstultiens.setsmith.core.data.settings.SETTINGS_STORE_NAME
import io.github.tobinstultiens.setsmith.core.domain.settings.DeviceWeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import javax.inject.Singleton

/** The settings DataStore and the settings repository backed by it. */
@Module
@InstallIn(SingletonComponent::class)
internal object SettingsModule {
    /** The one DataStore of the settings file; backup reads it. A committed restore is installed before it opens. */
    @Provides
    @Singleton
    fun provideSettingsDataStore(
        @ApplicationContext context: Context,
        restoreInstaller: RestoreInstaller,
    ): DataStore<Preferences> {
        AppProcess.requireDataProcess()
        restoreInstaller.installPendingRestore()
        return PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile(SETTINGS_STORE_NAME) },
        )
    }

    @Provides
    @Singleton
    fun provideDeviceWeekStart(
        @ApplicationContext context: Context,
    ): DeviceWeekStart = AndroidDeviceWeekStart(context)

    @Provides
    @Singleton
    fun provideSettingsRepository(
        dataStore: DataStore<Preferences>,
        deviceWeekStart: DeviceWeekStart,
    ): SettingsRepository = DataStoreSettingsRepository(dataStore, deviceWeekStart)
}
