package io.github.tobinstultiens.setsmith.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutTransferDao
import io.github.tobinstultiens.setsmith.core.data.repository.BackupSchedulingWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository

/** Copying and moving a day's workout (LOG-08). */
@Module
@InstallIn(SingletonComponent::class)
internal object WorkoutTransferModule {
    /** A copy or move adds or moves logged sets, so it reschedules the automatic backup (DAT-02). */
    @Provides
    fun provideWorkoutTransferRepository(
        repository: RoomWorkoutTransferRepository,
        scheduler: AutomaticBackupScheduler,
    ): WorkoutTransferRepository = BackupSchedulingWorkoutTransferRepository(repository, scheduler)

    @Provides
    fun provideWorkoutTransferDao(database: SetsmithDatabase): WorkoutTransferDao = database.workoutTransferDao()
}
