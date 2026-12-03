package io.github.tobinstultiens.setsmith.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.domain.di.DefaultDispatcher
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock

/** Dispatchers and the clock are injected, never referenced directly. */
@Module
@InstallIn(SingletonComponent::class)
object DispatchersModule {
    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @DefaultDispatcher
    fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    /** The system clock in the device's current time zone, which may change while the app runs ([DeviceClock]). */
    @Provides
    fun provideClock(): Clock = DeviceClock
}
