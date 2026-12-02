package io.github.tobinstultiens.setsmith.core.data.di

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.settings.DataStoreSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import javax.inject.Singleton

/** Binds the settings repository to its DataStore implementation. */
@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    @Provides
    @Singleton
    fun provideSettingsRepository(
        @ApplicationContext context: Context,
    ): SettingsRepository =
        DataStoreSettingsRepository(
            PreferenceDataStoreFactory.create(
                produceFile = { context.preferencesDataStoreFile("settings") },
            ),
        )
}
