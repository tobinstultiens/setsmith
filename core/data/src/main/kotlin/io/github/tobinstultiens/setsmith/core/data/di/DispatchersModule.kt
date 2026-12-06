package io.github.tobinstultiens.setsmith.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.log.DataLog
import io.github.tobinstultiens.setsmith.core.domain.di.ApplicationScope
import io.github.tobinstultiens.setsmith.core.domain.di.DefaultDispatcher
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock
import javax.inject.Singleton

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

    /**
     * Lives as long as the process, for work a screen hands over as it is left; a failure is logged and never crashes
     * the app.
     */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): CoroutineScope =
        CoroutineScope(
            SupervisorJob() + ioDispatcher +
                CoroutineExceptionHandler {
                    _,
                    failure,
                    ->
                    DataLog.warn("App", "Work after leaving a screen failed", failure)
                },
        )

    /** The system clock in the device's current time zone, which may change while the app runs ([DeviceClock]). */
    @Provides
    fun provideClock(): Clock = DeviceClock
}
