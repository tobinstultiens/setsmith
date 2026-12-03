package io.github.tobinstultiens.setsmith.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutTimeDao
import io.github.tobinstultiens.setsmith.core.data.repository.BackupSchedulingWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository

/** The workout timer (LOG-10). */
@Module
@InstallIn(SingletonComponent::class)
internal object WorkoutTimeModule {
    /** Workout times are part of the workout log, so every change to them reschedules the automatic backup (DAT-02). */
    @Provides
    fun provideWorkoutTimeRepository(
        repository: RoomWorkoutTimeRepository,
        scheduler: AutomaticBackupScheduler,
    ): WorkoutTimeRepository = BackupSchedulingWorkoutTimeRepository(repository, scheduler)

    @Provides
    fun provideWorkoutTimeDao(database: SetsmithDatabase): WorkoutTimeDao = database.workoutTimeDao()
}
