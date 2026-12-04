package io.github.tobinstultiens.setsmith.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.dao.GoalDao
import io.github.tobinstultiens.setsmith.core.data.repository.BackupSchedulingGoalRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.repository.GoalRepository

/** Exercise goals (PRG-07). */
@Module
@InstallIn(SingletonComponent::class)
internal object GoalModule {
    /** Goals are the user's data, so every change to them reschedules the automatic backup (DAT-02). */
    @Provides
    fun provideGoalRepository(
        repository: RoomGoalRepository,
        scheduler: AutomaticBackupScheduler,
    ): GoalRepository = BackupSchedulingGoalRepository(repository, scheduler)

    @Provides
    fun provideGoalDao(database: SetsmithDatabase): GoalDao = database.goalDao()
}
