package io.github.tobinstultiens.setsmith.core.data.di

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.backup.AppProcess
import io.github.tobinstultiens.setsmith.core.data.resttimer.DataStoreRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.data.resttimer.restTimerStoreFile
import io.github.tobinstultiens.setsmith.core.domain.repository.RestTimerStateRepository
import javax.inject.Singleton

/**
 * The running rest timer (TLS-01), in `no_backup`: it survives the app being killed, but it is neither in a backup
 * file nor in Android's own backup, so a restore never brings back a timer. The only DataStore of that file. Not
 * wrapped to schedule the automatic backup: nothing of it is backed up.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object RestTimerModule {
    @Provides
    @Singleton
    fun provideRestTimerState(
        @ApplicationContext context: Context,
    ): RestTimerStateRepository {
        AppProcess.requireDataProcess()
        return DataStoreRestTimerStateRepository(
            PreferenceDataStoreFactory.create(
                produceFile = { restTimerStoreFile(context) },
            ),
        )
    }
}
