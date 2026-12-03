package io.github.tobinstultiens.setsmith.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.dao.SupersetDao
import io.github.tobinstultiens.setsmith.core.data.repository.BackupSchedulingSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository

/** Supersets (LOG-11). */
@Module
@InstallIn(SingletonComponent::class)
internal object SupersetModule {
    /** Supersets are part of the workout log, so every change to them reschedules the automatic backup (DAT-02). */
    @Provides
    fun provideSupersetRepository(
        repository: RoomSupersetRepository,
        scheduler: AutomaticBackupScheduler,
    ): SupersetRepository = BackupSchedulingSupersetRepository(repository, scheduler)

    @Provides
    fun provideSupersetDao(database: SetsmithDatabase): SupersetDao = database.supersetDao()
}
