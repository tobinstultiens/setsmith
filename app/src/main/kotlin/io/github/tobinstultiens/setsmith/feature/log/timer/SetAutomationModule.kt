package io.github.tobinstultiens.setsmith.feature.log.timer

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.domain.usecase.SetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.TimerSetAutomation

/** What follows a saved or ticked set in the app: the automatic starts and stops of both timers (LOG-10, TLS-01). */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class SetAutomationModule {
    @Binds
    abstract fun bindSetAutomation(automation: TimerSetAutomation): SetAutomation
}
